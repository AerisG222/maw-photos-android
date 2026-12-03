package us.mikeandwan.photos.ui.screens.mediaFeedItem

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.datasource.HttpDataSource
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import us.mikeandwan.photos.domain.MediaFeed
import us.mikeandwan.photos.domain.MediaFeedRepository
import us.mikeandwan.photos.domain.MediaPreferenceRepository
import us.mikeandwan.photos.domain.models.MediaFeedSubject
import us.mikeandwan.photos.domain.models.MediaPreference
import us.mikeandwan.photos.domain.services.MediaListAction
import us.mikeandwan.photos.domain.services.MediaListService
import us.mikeandwan.photos.ui.components.mediapager.MediaListPagerActions
import us.mikeandwan.photos.ui.components.mediapager.MediaPagerActions
import us.mikeandwan.photos.ui.components.mediapager.MediaPagerUiState
import us.mikeandwan.photos.ui.components.mediapager.toMediaPagerUiState

// how close to the end of what has been loaded the pager gets before the next page is asked for
private const val PAGING_THRESHOLD = 4

@HiltViewModel(assistedFactory = MediaFeedItemViewModel.Factory::class)
class MediaFeedItemViewModel
    @AssistedInject
    constructor(
        @Assisted subject: MediaFeedSubject,
        @Assisted mediaId: Uuid,
        private val mediaFeedRepository: MediaFeedRepository,
        private val mediaPreferenceRepository: MediaPreferenceRepository,
        val videoPlayerDataSourceFactory: HttpDataSource.Factory,
        private val mediaListService: MediaListService,
    ) : ViewModel(),
        MediaPagerActions by MediaListPagerActions(mediaListService) {
        @AssistedFactory
        interface Factory {
            fun create(
                subject: MediaFeedSubject,
                mediaId: Uuid,
            ): MediaFeedItemViewModel
        }

        private var feed: MediaFeed? = null

        private val slideshowDurationInMillisFlow = mediaPreferenceRepository
            .getSlideshowIntervalSeconds()
            .map { seconds -> (seconds * 1000).toLong() }
            .stateIn(
                viewModelScope,
                WhileSubscribed(5000),
                (MediaPreference().slideshowIntervalSeconds * 1000).toLong(),
            )

        // the category in this state is the active media's, so it changes as the pager moves
        // rather than being fixed for the screen - a media feed spans categories, and the title is
        // drawn from it
        val uiState: StateFlow<MediaPagerUiState> = mediaListService.state
            .map { it.toMediaPagerUiState() }
            .onEach { state ->
                // the feed is paged, so swiping toward the end of what has been loaded has to
                // fetch more or the pager simply stops at a page boundary
                loadMoreIfNeeded(state.activeIndex, state.media.size)
            }.stateIn(viewModelScope, WhileSubscribed(5000), MediaPagerUiState())

        // Finds the feed for the subject being browsed - the one the grid accumulated, unless the
        // pager is the first thing on screen: a link opened into a feed, or a restore after process
        // death, arrives here without the grid having run.
        init {
            viewModelScope.launch {
                val acquired = mediaFeedRepository.acquire(subject)

                feed = acquired

                mediaListService.initialize(
                    acquired.media,
                    slideshowDurationInMillisFlow,
                    acquired.isLoadingMedia,
                )

                if (acquired.media.value.isEmpty()) {
                    loadNextPage()
                }
            }

            mediaListService.onAction(MediaListAction.SetActiveId(mediaId))
        }

        override fun onCleared() {
            feed?.let { mediaFeedRepository.release(it.subject) }
        }

        private fun loadMoreIfNeeded(
            activeIndex: Int,
            loadedCount: Int,
        ) {
            if (activeIndex >= 0 && activeIndex >= loadedCount - PAGING_THRESHOLD) {
                loadNextPage()
            }
        }

        // nothing to do with the outcome here: a failure has already been reported the way every
        // other failed call is, and the pager simply stops at what it has
        private fun loadNextPage() {
            val feed = feed ?: return

            viewModelScope.launch {
                feed
                    .loadNextPage()
                    .collect { }
            }
        }
    }
