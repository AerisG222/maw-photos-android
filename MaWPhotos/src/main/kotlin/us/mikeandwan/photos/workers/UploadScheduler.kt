package us.mikeandwan.photos.workers

import android.content.Context
import android.net.Uri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import us.mikeandwan.photos.data.repository.FileStorageRepository

/**
 * Queues files shared into the app for upload: each is copied somewhere the app owns, since the
 * share's own uri stops being readable once the sharing app lets go of it, and then handed to
 * [UploadWorker] to send once the device is on an unmetered network.
 */
@Singleton
class UploadScheduler
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val fileStorageRepository: FileStorageRepository,
    ) {
        suspend fun enqueue(mediaUris: List<Uri>) {
            mediaUris.forEach { uri ->
                val file = fileStorageRepository.saveFileToUpload(uri) ?: return@forEach

                val constraints = Constraints
                    .Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .build()

                val work = OneTimeWorkRequestBuilder<UploadWorker>()
                    .setBackoffCriteria(
                        BackoffPolicy.EXPONENTIAL,
                        1,
                        TimeUnit.MINUTES,
                    ).setConstraints(constraints)
                    .setInputData(workDataOf(UploadWorker.KEY_FILENAME to file.path))
                    .build()

                // keyed by the file, so sharing the same one again replaces its queued upload
                // rather than sending it twice
                WorkManager.getInstance(context).enqueueUniqueWork(
                    "upload ${file.path}",
                    ExistingWorkPolicy.REPLACE,
                    work,
                )
            }
        }
    }
