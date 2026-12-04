package us.mikeandwan.photos.ui.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import us.mikeandwan.photos.data.repository.ErrorRepository
import us.mikeandwan.photos.di.ApplicationScope
import us.mikeandwan.photos.domain.services.WidgetRandomPhotoService

class RandomPhotoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = RandomPhotoWidget()

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface RandomPhotoWidgetReceiverEntryPoint {
        fun widgetRandomPhotoService(): WidgetRandomPhotoService

        fun errorRepository(): ErrorRepository

        // the fetch outlives this receiver's call, so it runs on the process's own scope rather
        // than on one made per receiver and never cancelled
        @ApplicationScope
        fun applicationScope(): CoroutineScope
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)

        val entryPoint =
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                RandomPhotoWidgetReceiverEntryPoint::class.java,
            )

        val service = entryPoint.widgetRandomPhotoService()
        val errorRepository = entryPoint.errorRepository()
        val scope = entryPoint.applicationScope()

        // Trigger an immediate fetch when widgets are added or updated
        scope.launch {
            try {
                service.fetchAndRefreshAllWidgets(context)
            } catch (e: CancellationException) {
                // a cancelled caller has to stop, not carry on as though this had merely failed
                throw e
            } catch (e: Exception) {
                errorRepository.logError("RandomPhotoWidgetReceiver: Exception in onUpdate scope", e)
            }
        }
    }
}
