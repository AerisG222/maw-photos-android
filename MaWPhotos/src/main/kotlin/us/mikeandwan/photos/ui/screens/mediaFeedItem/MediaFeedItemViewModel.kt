package us.mikeandwan.photos.ui.screens.mediaFeedItem

import androidx.lifecycle.ViewModel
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

@HiltViewModel
class MediaFeedItemViewModel
    @Inject
    constructor(
        private val mediaFeedRepository: MediaFeedRepository,
        private val mediaPreferenceRepository: MediaPreferenceRepository,
        val videoPlayerDataSourceFactory: HttpDataSource.Factory,
        private val mediaListService: MediaListService,
    ) : ViewModel(),
        MediaPagerActions by MediaListPagerActions(mediaListService) {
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

        /**
         * Finds the feed for the subject being browsed - the one the grid accumulated, unless the
         * pager is the first thing on screen: a link opened into a feed, or a restore after process
         * death, arrives here without the grid having run.
         */
        fun initState(
            subject: MediaFeedSubject,
            mediaId: Uuid,
        ) {
            viewModelScope.launch {
                val feed = holdFeed(subject)

                if (feed.media.value.isEmpty()) {
                    loadNextPage()
                }
            }

            mediaListService.onAction(MediaListAction.SetActiveId(mediaId))
        }

        // the service keeps its own scope over flows that outlive this screen - the feed, the
        // preferences, the granted scopes - so it has to be told when this view model is done with
        // it, or it stays subscribed for the rest of the session
        override fun onCleared() {
            mediaListService.close()
            feed?.let { mediaFeedRepository.release(it.subject) }
        }

        fun reset() {
            mediaListService.onAction(MediaListAction.Reset)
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

        // leaving the pager keeps this view model while its entry is on the stack, so coming back
        // asks again for the feed it already has
        private suspend fun holdFeed(subject: MediaFeedSubject): MediaFeed {
            feed?.takeIf { it.subject == subject }?.let { return it }

            val acquired = mediaFeedRepository.acquire(subject)

            feed?.let { mediaFeedRepository.release(it.subject) }
            feed = acquired

            mediaListService.initialize(
                acquired.media,
                slideshowDurationInMillisFlow,
                acquired.isLoadingMedia,
            )

            return acquired
        }
    }
