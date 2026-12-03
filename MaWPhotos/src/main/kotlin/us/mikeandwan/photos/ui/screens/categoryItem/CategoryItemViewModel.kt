package us.mikeandwan.photos.ui.screens.categoryItem

import androidx.lifecycle.viewModelScope
import androidx.media3.datasource.HttpDataSource
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import us.mikeandwan.photos.domain.CategoryRepository
import us.mikeandwan.photos.domain.MediaPreferenceRepository
import us.mikeandwan.photos.domain.models.MediaPreference
import us.mikeandwan.photos.domain.services.MediaListAction
import us.mikeandwan.photos.domain.services.MediaListService
import us.mikeandwan.photos.ui.components.mediapager.MediaListPagerActions
import us.mikeandwan.photos.ui.components.mediapager.MediaPagerActions
import us.mikeandwan.photos.ui.components.mediapager.MediaPagerUiState
import us.mikeandwan.photos.ui.components.mediapager.toMediaPagerUiState
import us.mikeandwan.photos.ui.screens.category.BaseCategoryViewModel

@HiltViewModel(assistedFactory = CategoryItemViewModel.Factory::class)
class CategoryItemViewModel
    @AssistedInject
    constructor(
        @Assisted key: CategoryItemNavKey,
        categoryRepository: CategoryRepository,
        mediaPreferenceRepository: MediaPreferenceRepository,
        val videoPlayerDataSourceFactory: HttpDataSource.Factory,
        private val mediaListService: MediaListService,
    ) : BaseCategoryViewModel(categoryRepository),
        MediaPagerActions by MediaListPagerActions(mediaListService) {
        @AssistedFactory
        interface Factory {
            fun create(key: CategoryItemNavKey): CategoryItemViewModel
        }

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

            applyFilters(key.filters)
            loadCategory(key.categoryId)
            loadMedia(key.categoryId)

            mediaListService.onAction(MediaListAction.SetActiveId(key.mediaId))
        }
    }
