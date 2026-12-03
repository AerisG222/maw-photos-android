package us.mikeandwan.photos.ui.screens.category

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlin.uuid.Uuid
import kotlinx.serialization.Serializable
import us.mikeandwan.photos.ui.LocalMawAppActions
import us.mikeandwan.photos.ui.components.topbar.TopBarFilterMenu
import us.mikeandwan.photos.ui.components.topbar.TopBarState
import us.mikeandwan.photos.ui.navigation.LocalEntryTopBar

@Serializable
data class CategoryNavKey(
    val categoryId: Uuid,
) : NavKey

fun EntryProviderScope<NavKey>.category() {
    entry<CategoryNavKey> { args ->
        CategoryRoute(key = args)
    }
}

@Composable
private fun CategoryRoute(
    key: CategoryNavKey,
    vm: CategoryViewModel = hiltViewModel<CategoryViewModel, CategoryViewModel.Factory> { it.create(key) },
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val appActions = LocalMawAppActions.current
    val topBar = LocalEntryTopBar.current

    // runs each time the grid comes back on screen - from the pager above it, say
    LaunchedEffect(Unit) {
        vm.refreshFromCache()
    }

    LaunchedEffect(uiState.isLoading) {
        if (uiState.isLoading) {
            topBar.update(
                TopBarState(title = "Loading..."),
            )
        }
    }

    LaunchedEffect(uiState.category, uiState.filters) {
        uiState.category?.let {
            topBar.update(
                TopBarState(
                    tinyVerticalTitlePrefix = it.year.toString(),
                    title = it.name,
                    filterMenu = TopBarFilterMenu(uiState.filters, vm::setFilters),
                ),
            )
        }
    }

    CategoryScreen(
        uiState = uiState,
        onMediaClicked = { media ->
            appActions.navigateToCategoryItem(media.categoryId, media.id, uiState.filters)
        },
        onToggleFavorite = { media -> vm.toggleFavorite(media) },
        onSetFilters = { vm.setFilters(it) },
    )
}
