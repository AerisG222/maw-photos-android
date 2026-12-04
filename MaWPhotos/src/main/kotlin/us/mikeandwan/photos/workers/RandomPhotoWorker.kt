package us.mikeandwan.photos.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.coroutines.cancellation.CancellationException
import us.mikeandwan.photos.data.repository.ErrorRepository
import us.mikeandwan.photos.domain.services.WidgetRandomPhotoService

@HiltWorker
class RandomPhotoWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted workerParams: WorkerParameters,
        private val widgetRandomPhotoService: WidgetRandomPhotoService,
        private val errorRepository: ErrorRepository,
    ) : CoroutineWorker(context, workerParams) {
        companion object {
            const val WORK_NAME = "RandomPhotoWidgetWorker"

            // a few tries on the usual backoff covers a dropped connection or a server hiccup.
            // past that the problem is not going away in minutes - signed out, say - and the next
            // hourly run is soon enough to look again
            private const val MAX_ATTEMPTS = 3
        }

        override suspend fun doWork(): Result =
            try {
                when {
                    widgetRandomPhotoService.fetchAndRefreshAllWidgets(applicationContext) -> Result.success()
                    runAttemptCount + 1 < MAX_ATTEMPTS -> Result.retry()
                    else -> Result.success()
                }
            } catch (e: CancellationException) {
                // a cancelled caller has to stop, not carry on as though this had merely failed
                throw e
            } catch (e: Exception) {
                errorRepository.logError("RandomPhotoWorker: Exception in doWork", e)
                Result.failure()
            }
    }
