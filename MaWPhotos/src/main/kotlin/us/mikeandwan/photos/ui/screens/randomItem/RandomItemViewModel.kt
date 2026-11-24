package us.mikeandwan.photos.ui.screens.randomItem

import androidx.lifecycle.viewModelScope
import androidx.media3.datasource.HttpDataSource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import us.mikeandwan.photos.domain.RandomMediaRepository
import us.mikeandwan.photos.domain.RandomPreferenceRepository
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

@HiltViewModel
class RandomItemViewModel
    @Inject
    constructor(
        randomMediaRepository: RandomMediaRepository,
        randomPreferenceRepository: RandomPreferenceRepository,
        val videoPlayerDataSourceFactory: HttpDataSource.Factory,
        private val mediaListService: MediaListService,
    ) : BaseRandomViewModel(randomMediaRepository),
        MediaPagerActions by MediaListPagerActions(mediaListService) {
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
        }

        fun reset() {
            setActiveId(Uuid.NIL)
        }

        fun initState(id: Uuid) {
            mediaListService.onAction(MediaListAction.SetActiveId(id))
        }

        // the service keeps its own scope over flows that outlive this screen - the feed, the
        // preferences, the granted scopes - so it has to be told when this view model is done with
        // it, or it stays subscribed for the rest of the session
        override fun onCleared() {
            mediaListService.close()
        }
    }
