package us.mikeandwan.photos.ui.screens.mediaFeedItem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlin.uuid.Uuid
import kotlinx.serialization.Serializable
import us.mikeandwan.photos.domain.models.MediaFeedSubject
import us.mikeandwan.photos.ui.LocalMawAppActions
import us.mikeandwan.photos.ui.components.mediapager.MediaPagerScreen
import us.mikeandwan.photos.ui.components.topbar.TopBarState
import us.mikeandwan.photos.ui.navigation.LocalEntryTopBar

@Serializable
data class PersonMediaItemNavKey(
    val personId: Uuid,
    val mediaId: Uuid,
) : NavKey

@Serializable
data class ClanMediaItemNavKey(
    val clanId: Uuid,
    val mediaId: Uuid,
) : NavKey

@Serializable
data class PlaceMediaItemNavKey(
    val placeId: Uuid,
    val mediaId: Uuid,
) : NavKey

fun EntryProviderScope<NavKey>.mediaFeedItem() {
    entry<PersonMediaItemNavKey> { args ->
        MediaFeedItemRoute(
            subject = MediaFeedSubject.Person(args.personId),
            mediaId = args.mediaId,
        )
    }

    entry<ClanMediaItemNavKey> { args ->
        MediaFeedItemRoute(
            subject = MediaFeedSubject.Clan(args.clanId),
            mediaId = args.mediaId,
        )
    }

    entry<PlaceMediaItemNavKey> { args ->
        MediaFeedItemRoute(
            subject = MediaFeedSubject.Place(args.placeId),
            mediaId = args.mediaId,
        )
    }
}

// the view model is handed over as the pager's MediaPagerActions - the interface it implements so
// the pager can be previewed and tested without one - not as a view model to read state from
@Suppress("ComposeViewModelForwarding")
@Composable
private fun MediaFeedItemRoute(
    subject: MediaFeedSubject,
    mediaId: Uuid,
    vm: MediaFeedItemViewModel = hiltViewModel<MediaFeedItemViewModel, MediaFeedItemViewModel.Factory> {
        it.create(subject, mediaId)
    },
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val appActions = LocalMawAppActions.current
    val topBar = LocalEntryTopBar.current

    // a media feed spans categories, so the title follows the media rather than the subject - which
    // is the same thing the random feed does, and for the same reason
    LaunchedEffect(uiState.category, subject) {
        uiState.category?.let {
            topBar.update(
                TopBarState(
                    title = it.name,
                    tinyVerticalTitlePrefix = it.year.toString(),
                ),
            )
        }
    }

    MediaPagerScreen(
        uiState = uiState,
        videoPlayerDataSourceFactory = vm.videoPlayerDataSourceFactory,
        actions = vm,
        onSelectPerson = { appActions.navigateToMediaFeed(MediaFeedSubject.Person(it)) },
        onSelectPlace = { appActions.navigateToPlace(it) },
    )
}
