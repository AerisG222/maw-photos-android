package us.mikeandwan.photos.ui.screens.categoryItem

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
import us.mikeandwan.photos.domain.models.MediaFilters
import us.mikeandwan.photos.ui.LocalMawAppActions
import us.mikeandwan.photos.ui.components.loading.Loading
import us.mikeandwan.photos.ui.components.mediapager.MediaPagerScreen
import us.mikeandwan.photos.ui.components.topbar.TopBarState
import us.mikeandwan.photos.ui.navigation.LocalEntryTopBar

@Serializable
data class CategoryItemNavKey(
    val categoryId: Uuid,
    val mediaId: Uuid,
    // the grid's filters, carried along so next, previous and the slideshow walk what it showed
    val filters: MediaFilters = MediaFilters(),
) : NavKey

fun EntryProviderScope<NavKey>.categoryItem() {
    entry<CategoryItemNavKey> { args ->
        CategoryItemRoute(key = args)
    }
}

// the view model is handed over as the pager's MediaPagerActions - the interface it implements so
// the pager can be previewed and tested without one - not as a view model to read state from
@Suppress("ComposeViewModelForwarding")
@Composable
private fun CategoryItemRoute(
    key: CategoryItemNavKey,
    vm: CategoryItemViewModel = hiltViewModel<CategoryItemViewModel, CategoryItemViewModel.Factory> {
        it.create(key)
    },
) {
    val categoryId = key.categoryId
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val appActions = LocalMawAppActions.current
    val topBar = LocalEntryTopBar.current

    LaunchedEffect(uiState.category, categoryId) {
        uiState.category?.let {
            if (it.id == categoryId) {
                topBar.update(
                    TopBarState(
                        title = it.name,
                        tinyVerticalTitlePrefix = it.year.toString(),
                    ),
                )
            }
        }
    }

    if (uiState.category?.id != categoryId || uiState.activeMedia?.id != uiState.activeId) {
        Loading()
        return
    }

    MediaPagerScreen(
        uiState = uiState,
        videoPlayerDataSourceFactory = vm.videoPlayerDataSourceFactory,
        actions = vm,
        onSelectPerson = { appActions.navigateToMediaFeed(MediaFeedSubject.Person(it)) },
        onSelectPlace = { appActions.navigateToPlace(it) },
    )
}
