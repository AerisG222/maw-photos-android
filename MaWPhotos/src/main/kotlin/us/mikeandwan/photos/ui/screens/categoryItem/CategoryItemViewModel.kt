package us.mikeandwan.photos.ui.screens.categoryItem

import androidx.lifecycle.viewModelScope
import androidx.media3.datasource.HttpDataSource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import us.mikeandwan.photos.domain.CategoryRepository
import us.mikeandwan.photos.domain.MediaPreferenceRepository
import us.mikeandwan.photos.domain.models.MediaFilters
import us.mikeandwan.photos.domain.models.MediaPreference
import us.mikeandwan.photos.domain.services.MediaListAction
import us.mikeandwan.photos.domain.services.MediaListService
import us.mikeandwan.photos.ui.components.mediapager.MediaListPagerActions
import us.mikeandwan.photos.ui.components.mediapager.MediaPagerActions
import us.mikeandwan.photos.ui.components.mediapager.MediaPagerUiState
import us.mikeandwan.photos.ui.components.mediapager.toMediaPagerUiState
import us.mikeandwan.photos.ui.screens.category.BaseCategoryViewModel

@HiltViewModel
class CategoryItemViewModel
    @Inject
    constructor(
        categoryRepository: CategoryRepository,
        mediaPreferenceRepository: MediaPreferenceRepository,
        val videoPlayerDataSourceFactory: HttpDataSource.Factory,
        private val mediaListService: MediaListService,
    ) : BaseCategoryViewModel(categoryRepository),
        MediaPagerActions by MediaListPagerActions(mediaListService) {
        val uiState = mediaListService.state
            .map { it.toMediaPagerUiState() }
            .stateIn(viewModelScope, WhileSubscribed(5000), MediaPagerUiState())

        init {
            val slideshowDurationInMillisFlow = mediaPreferenceRepository
                .getSlideshowIntervalSeconds()
                .map { seconds -> (seconds * 1000).toLong() }
                .stateIn(
                    viewModelScope,
                    WhileSubscribed(5000),
                    (MediaPreference().slideshowIntervalSeconds * 1000).toLong(),
                )

            mediaListService.initialize(
                filteredMedia,
                slideshowDurationInMillisFlow,
            )
        }

        fun initState(
            categoryId: Uuid,
            mediaId: Uuid,
            filters: MediaFilters = MediaFilters(),
        ) {
            applyFilters(filters)
            mediaListService.onAction(MediaListAction.Reset)
            // clearing the state is left to [reset], whose empty media list reaches the service
            // through the wiring [initialize] set up and comes back out of its state a hop later
            reset()

            loadCategory(categoryId)
            loadMedia(categoryId)

            mediaListService.onAction(MediaListAction.SetActiveId(mediaId))
        }

        // the service keeps its own scope over flows that outlive this screen - the feed, the
        // preferences, the granted scopes - so it has to be told when this view model is done with
        // it, or it stays subscribed for the rest of the session
        override fun onCleared() {
            mediaListService.close()
        }
    }
