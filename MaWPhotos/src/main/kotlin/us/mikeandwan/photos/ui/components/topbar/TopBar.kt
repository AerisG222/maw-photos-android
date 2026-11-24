package us.mikeandwan.photos.ui.components.topbar

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import us.mikeandwan.photos.R
import us.mikeandwan.photos.domain.models.MediaFilters
import us.mikeandwan.photos.ui.components.filters.FilterMenu

/**
 * The Filters button for a screen whose listing can be narrowed.  It lives up here so that narrowing
 * a list does not cost any of the height the list could be using.
 */
data class TopBarFilterMenu(
    val filters: MediaFilters,
    val onChange: (MediaFilters) -> Unit,
    val showMediaType: Boolean = true,
)

// read-only, so the only way to change what the bar shows is to hand over a new state - a property
// changed in place would neither reach the state flow holding it nor be seen by compose
data class TopBarState(
    val show: Boolean = true,
    val showAppIcon: Boolean = true,
    val title: String = "",
    val initialSearchTerm: String = "",
    val showSearch: Boolean = false,
    val tinyVerticalTitlePrefix: String = "",
    val filterMenu: TopBarFilterMenu? = null,
)

// Stable selector for UI automation (baseline profile generation). The description below sits on
// the icon, which is not the node that takes the click - the button around it is - so the tag goes
// on the button. Surfaced to UiAutomator via `testTagsAsResourceId` enabled at the app root. Keep
// in sync with the matching literal in the :baselineprofile module's BaselineProfileGenerator.
const val APP_MENU_TAG = "appMenu"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar(
    scrollBehavior: TopAppBarScrollBehavior,
    state: TopBarState,
    onExpandNavMenu: () -> Unit,
    onBackClicked: () -> Unit,
    onSearch: (String) -> Unit,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopAppBar(
        modifier = modifier,
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            scrolledContainerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.primary,
        ),
        title = {
            if (state.showSearch) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(0.dp),
                ) {
                    TopSearchBar(
                        initialSearchTerm = state.initialSearchTerm,
                        onSearch = onSearch,
                        onClear = onClearSearch,
                    )
                }
            } else {
                Column {
                    if (state.tinyVerticalTitlePrefix.isNotEmpty()) {
                        Text(
                            text = state.tinyVerticalTitlePrefix,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                    }

                    Text(
                        text = state.title,
                        modifier = Modifier.basicMarquee(),
                        maxLines = 1,
                    )
                }
            }
        },
        navigationIcon = {
            if (state.showAppIcon) {
                IconButton(
                    onClick = onExpandNavMenu,
                    modifier = Modifier.testTag(APP_MENU_TAG),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_launch),
                        contentDescription = stringResource(R.string.application_menu_icon_description),
                        tint = Color.Unspecified,
                    )
                }
            } else {
                IconButton(onClick = onBackClicked) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.navigate_back_icon_description),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        actions = {
            state.filterMenu?.let { menu ->
                FilterMenu(
                    filters = menu.filters,
                    onChange = menu.onChange,
                    showMediaType = menu.showMediaType,
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.compose.ui.tooling.preview.Preview
@Composable
private fun TopBarPreview() {
    MaterialTheme {
        TopBar(
            scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(),
            state = TopBarState(
                showAppIcon = true,
                title = "Test Title",
                tinyVerticalTitlePrefix = "2024",
            ),
            onExpandNavMenu = {},
            onBackClicked = {},
            onSearch = {},
            onClearSearch = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.compose.ui.tooling.preview.Preview
@Composable
private fun TopBarBackPreview() {
    MaterialTheme {
        TopBar(
            scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(),
            state = TopBarState(
                showAppIcon = false,
                title = "Back Title",
            ),
            onExpandNavMenu = {},
            onBackClicked = {},
            onSearch = {},
            onClearSearch = {},
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@androidx.compose.ui.tooling.preview.Preview
@Composable
private fun TopBarFilterMenuPreview() {
    MaterialTheme {
        TopBar(
            scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(),
            state = TopBarState(
                title = "Filtered Title",
                filterMenu = TopBarFilterMenu(filters = MediaFilters(favoritesOnly = true), onChange = {}),
            ),
            onExpandNavMenu = {},
            onBackClicked = {},
            onSearch = {},
            onClearSearch = {},
        )
    }
}
