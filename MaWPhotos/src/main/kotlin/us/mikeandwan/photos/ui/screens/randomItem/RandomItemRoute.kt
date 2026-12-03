package us.mikeandwan.photos.ui.screens.randomItem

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
import us.mikeandwan.photos.ui.components.mediapager.OverlayYearName
import us.mikeandwan.photos.ui.components.topbar.TopBarState
import us.mikeandwan.photos.ui.navigation.LocalEntryTopBar

@Serializable
data class RandomItemNavKey(
    val mediaId: Uuid,
) : NavKey

fun EntryProviderScope<NavKey>.randomItem() {
    entry<RandomItemNavKey> { args ->
        RandomItemRoute(key = args)
    }
}

// the view model is handed over as the pager's MediaPagerActions - the interface it implements so
// the pager can be previewed and tested without one - not as a view model to read state from
@Suppress("ComposeViewModelForwarding")
@Composable
private fun RandomItemRoute(
    key: RandomItemNavKey,
    vm: RandomItemViewModel = hiltViewModel<RandomItemViewModel, RandomItemViewModel.Factory> { it.create(key) },
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val appActions = LocalMawAppActions.current
    val topBar = LocalEntryTopBar.current

    LaunchedEffect(Unit) {
        topBar.update(
            TopBarState(title = "Random"),
        )
    }

    MediaPagerScreen(
        uiState = uiState,
        videoPlayerDataSourceFactory = vm.videoPlayerDataSourceFactory,
        actions = vm,
        onSelectPerson = { appActions.navigateToMediaFeed(MediaFeedSubject.Person(it)) },
        onSelectPlace = { appActions.navigateToPlace(it) },
        topLeftContent = {
            uiState.category?.let {
                OverlayYearName(
                    category = it,
                    onClickYear = { year -> appActions.navigateToCategories(year) },
                    onClickCategory = { category -> appActions.navigateToCategory(category.id) },
                )
            }
        },
    )
}
