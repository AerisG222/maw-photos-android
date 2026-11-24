package us.mikeandwan.photos.workers

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.net.HttpURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import us.mikeandwan.photos.R
import us.mikeandwan.photos.api.ApiResult
import us.mikeandwan.photos.api.UploadApiClient
import us.mikeandwan.photos.domain.FileStorageRepository
import us.mikeandwan.photos.domain.NotificationIdRepository
import us.mikeandwan.photos.domain.NotificationPreferenceRepository
import us.mikeandwan.photos.ui.MainActivity
import us.mikeandwan.photos.utils.NOTIFICATION_CHANNEL_ID_UPLOAD_FILES
import us.mikeandwan.photos.utils.PendingIntentFlagHelper

@HiltWorker
class UploadWorker
    @AssistedInject
    constructor(
        @Assisted appContext: Context,
        @Assisted params: WorkerParameters,
        private val apiClient: UploadApiClient,
        private val preferenceRepository: NotificationPreferenceRepository,
        private val notificationManager: NotificationManager,
        private val fileStorageRepository: FileStorageRepository,
        private val notificationIdRepository: NotificationIdRepository,
    ) : CoroutineWorker(appContext, params) {
        companion object {
            const val KEY_FILENAME = "filename"
            const val KEY_FAILURE_REASON = "failure_reason"
            const val MAX_RETRIES = 8
        }

        override suspend fun doWork(): Result =
            withContext(Dispatchers.IO) {
                val file = inputData.getString(KEY_FILENAME)
                val fileToUpload = getValidatedFile(file)
                    ?: return@withContext Result.failure(
                        workDataOf(KEY_FAILURE_REASON to "invalid file: $file"),
                    )

                // the client reports a failed upload as a result rather than by throwing, so the
                // outcome has to be read from what it answers - a try/catch around the call never
                // sees a failure, and would delete the file as though it had been uploaded
                val result = apiClient.uploadFile(fileToUpload)

                // the client also turns cancellation into an error result, and a worker that has
                // been stopped must not go on to give up on the file and delete it
                ensureActive()

                when (val outcome = uploadOutcome(result, runAttemptCount)) {
                    UploadOutcome.Uploaded -> {
                        fileToUpload.delete()
                        showNotification(title = "Media Uploaded!", message = "File uploaded.")
                        fileStorageRepository.refreshPendingUploads()

                        Result.success()
                    }

                    UploadOutcome.Retry -> {
                        Result.retry()
                    }

                    is UploadOutcome.GaveUp -> {
                        showNotification(title = "Upload Failed", message = outcome.notificationMessage())
                        fileToUpload.delete()
                        fileStorageRepository.refreshPendingUploads()

                        Result.failure(
                            workDataOf(KEY_FAILURE_REASON to outcome.reason),
                        )
                    }
                }
            }

        private fun getValidatedFile(filename: String?): File? {
            if (filename.isNullOrBlank() || !File(filename).exists()) {
                return null
            }

            return File(filename)
        }

        private suspend fun showNotification(
            title: String,
            message: String,
        ) {
            val i = Intent(applicationContext, MainActivity::class.java)
            val pendingIntentFlag = PendingIntentFlagHelper.getMutableFlag(PendingIntent.FLAG_UPDATE_CURRENT)
            val detailsIntent = PendingIntent.getActivity(applicationContext, 0, i, pendingIntentFlag)

            val builder =
                NotificationCompat
                    .Builder(applicationContext, NOTIFICATION_CHANNEL_ID_UPLOAD_FILES)
                    .setSmallIcon(R.drawable.ic_status_notification)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setContentIntent(detailsIntent)
                    .setAutoCancel(true)
                    .setBadgeIconType(NotificationCompat.BADGE_ICON_LARGE)

            if (preferenceRepository.getDoVibrate().first()) {
                builder.setVibrate(longArrayOf(300, 300))
            }

            val notification = builder.build()

            notificationManager.notify(notificationIdRepository.getAndInc(), notification)
        }
    }

internal sealed interface UploadOutcome {
    data object Uploaded : UploadOutcome

    data object Retry : UploadOutcome

    data class GaveUp(
        val reason: String,
        // the server refused the file itself, as opposed to every attempt failing to get through.
        // the two ask different things of the user: trying the same file again will not help the
        // first, and is exactly what the second needs.
        val wasRejected: Boolean,
    ) : UploadOutcome
}

/**
 * What the failure notification tells the user, kept to what they can act on - the status code and
 * the server's own words are in [UploadOutcome.GaveUp.reason] for the work's output, not here.
 */
internal fun UploadOutcome.GaveUp.notificationMessage(): String =
    if (wasRejected) {
        "The server could not accept this file."
    } else {
        "File failed to upload after multiple attempts.  Please try again later."
    }

/**
 * What to do with a file once the API has answered an attempt to upload it.
 *
 * An empty answer is still a 2xx - the server took the file and simply said nothing about it - so
 * it counts as uploaded. A failure that could go differently next time is retried until
 * [UploadWorker.MAX_RETRIES] attempts have been made; one the server will answer the same way
 * however often it is asked is given up on straight away, rather than spending the retries and the
 * backoff on it.
 */
internal fun uploadOutcome(
    result: ApiResult<*>,
    runAttemptCount: Int,
): UploadOutcome =
    when (result) {
        is ApiResult.Success, ApiResult.Empty -> {
            UploadOutcome.Uploaded
        }

        is ApiResult.Error -> {
            val isRetryable = result.isRetryable()

            if (isRetryable && runAttemptCount < UploadWorker.MAX_RETRIES) {
                UploadOutcome.Retry
            } else {
                UploadOutcome.GaveUp(
                    reason = result.exception?.message ?: result.error,
                    wasRejected = !isRetryable,
                )
            }
        }
    }

/**
 * Whether asking again could get a different answer.
 *
 * No status code means the request never got an answer at all - no connection, a timeout, a reset
 * - which is exactly what a retry is for. 401 is retried because it says the session needs
 * renewing rather than anything about the file, and a sign in before the next attempt fixes it.
 * 408 and 429 are the server asking to be tried later, and a 5xx is the server's own trouble. Any
 * other 4xx is about the request itself - too large, not a type the server takes, not allowed -
 * and sending the same file again will be refused the same way.
 */
private fun ApiResult.Error.isRetryable(): Boolean {
    val code = errorCode ?: return true

    return when (code) {
        HttpURLConnection.HTTP_UNAUTHORIZED,
        HttpURLConnection.HTTP_CLIENT_TIMEOUT,
        HTTP_TOO_MANY_REQUESTS,
        -> true

        in 400..499 -> false

        else -> true
    }
}

// not one of HttpURLConnection's constants
private const val HTTP_TOO_MANY_REQUESTS = 429
