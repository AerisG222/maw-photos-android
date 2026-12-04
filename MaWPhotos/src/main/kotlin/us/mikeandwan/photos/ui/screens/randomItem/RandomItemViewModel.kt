package us.mikeandwan.photos.ui.screens.randomItem

import androidx.lifecycle.viewModelScope
import androidx.media3.datasource.HttpDataSource
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import us.mikeandwan.photos.data.repository.RandomMediaRepository
import us.mikeandwan.photos.data.repository.RandomPreferenceRepository
import us.mikeandwan.photos.domain.models.RandomPreference
import us.mikeandwan.photos.domain.services.MediaListAction
import us.mikeandwan.photos.domain.services.MediaListService
import us.mikeandwan.photos.ui.components.mediapager.MediaListPagerActions
import us.mikeandwan.photos.ui.components.mediapager.MediaPagerActions
import us.mikeandwan.photos.ui.components.mediapager.MediaPagerUiState
import us.mikeandwan.photos.ui.components.mediapager.toMediaPagerUiState
import us.mikeandwan.photos.ui.screens.random.BaseRandomViewModel

// how close to the end of what has been loaded the pager gets before the next page is asked for
private const val PAGING_THRESHOLD = 4

@HiltViewModel(assistedFactory = RandomItemViewModel.Factory::class)
class RandomItemViewModel
    @AssistedInject
    constructor(
        @Assisted key: RandomItemNavKey,
        randomMediaRepository: RandomMediaRepository,
        randomPreferenceRepository: RandomPreferenceRepository,
        val videoPlayerDataSourceFactory: HttpDataSource.Factory,
        private val mediaListService: MediaListService,
    ) : BaseRandomViewModel(randomMediaRepository),
        MediaPagerActions by MediaListPagerActions(mediaListService) {
        @AssistedFactory
        interface Factory {
            fun create(key: RandomItemNavKey): RandomItemViewModel
        }

        val uiState: StateFlow<MediaPagerUiState>

        init {
            val slideshowDurationInMillisFlow = randomPreferenceRepository
                .getSlideshowIntervalSeconds()
                .map { seconds -> (seconds * 1000).toLong() }
                .stateIn(
                    viewModelScope,
                    WhileSubscribed(5000),
                    (RandomPreference().slideshowIntervalSeconds * 1000).toLong(),
                )

            mediaListService.initialize(
                media,
                slideshowDurationInMillisFlow,
                randomMediaRepository.isLoadingNextPage,
            )

            uiState = mediaListService.state
                .map { it.toMediaPagerUiState() }
                .onEach { state ->
                    // swiping or a slideshow reaching the end of what has been loaded has to fetch
                    // more or the pager simply stops there
                    if (state.activeIndex >= 0 && state.activeIndex >= state.media.size - PAGING_THRESHOLD) {
                        loadNextPage()
                    }
                }.stateIn(viewModelScope, WhileSubscribed(5000), MediaPagerUiState())

            mediaListService.onAction(MediaListAction.SetActiveId(key.mediaId))
        }
    }
