package us.mikeandwan.photos.ui.screens.people

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.uuid.Uuid
import us.mikeandwan.photos.R
import us.mikeandwan.photos.domain.models.Clan
import us.mikeandwan.photos.domain.models.MediaFilters
import us.mikeandwan.photos.domain.models.PeoplePreference
import us.mikeandwan.photos.domain.models.Person
import us.mikeandwan.photos.domain.models.PersonSort
import us.mikeandwan.photos.ui.components.filters.NoFilterMatches
import us.mikeandwan.photos.ui.components.filters.ScrollToTopOnChange
import us.mikeandwan.photos.ui.components.mediagrid.MEDIA_GRID_ITEM_SIZE
import us.mikeandwan.photos.ui.components.mediagrid.MediaGridSkeleton
import us.mikeandwan.photos.ui.components.people.ClanSection
import us.mikeandwan.photos.ui.components.people.ClanSectionHeader
import us.mikeandwan.photos.ui.components.people.PersonCard
import us.mikeandwan.photos.ui.components.people.SelectionBar

// Stable selector for UI automation (baseline profile generation). Surfaced to UiAutomator via
// `testTagsAsResourceId` enabled at the app root. Keep in sync with the matching literal in the
// :baselineprofile module's BaselineProfileGenerator.
const val PEOPLE_GRID_TAG = "peopleGrid"

@Composable
fun PeopleScreen(
    uiState: PeopleUiState,
    onFilterChange: (String) -> Unit,
    onSetFilters: (MediaFilters) -> Unit,
    onToggleSort: () -> Unit,
    onToggleFavorite: (Person) -> Unit,
    onSelectPerson: (Person) -> Unit,
    onSelectClan: (Clan) -> Unit,
    onCreateClan: () -> Unit,
    onEditClanMembers: (Clan) -> Unit,
    onRenameClan: (Clan) -> Unit,
    onDeleteClan: (Clan) -> Unit,
    onToggleSelected: (Person) -> Unit,
    onClearSelection: () -> Unit,
    onSubmitPicking: () -> Unit,
    onCancelPicking: () -> Unit,
    onToggleClansExpanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyGridState()
    var previousFilter by remember { mutableStateOf(uiState.filter) }

    // the grid holds its place by key, so widening the list back out would otherwise leave it
    // parked wherever the first match happens to sit in the full list.  runs once the new list is
    // in hand, since scrolling any earlier would be undone by that same key-keeping
    LaunchedEffect(uiState.filter) {
        if (uiState.filter.isEmpty() && previousFilter.isNotEmpty()) {
            gridState.scrollToItem(0)
        }

        previousFilter = uiState.filter
    }

    ScrollToTopOnChange(uiState.filters) {
        gridState.scrollToItem(0)
    }

    if (uiState.isLoading) {
        MediaGridSkeleton(modifier = modifier)

        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        // the bar replaces the clan row while picking rather than joining it: the two are the same
        // strip of screen doing the same job at two different moments
        if (uiState.isPicking) {
            SelectionBar(
                title = pickingTitle(uiState.picking),
                selectedCount = uiState.selectedIds.size,
                submitLabel = if (uiState.picking is ClanPicking.Create) {
                    stringResource(id = R.string.clan_name_clan)
                } else {
                    stringResource(id = R.string.clan_save_people)
                },
                // an empty selection is a real answer when editing - it is how the last member is
                // removed - but creating an empty clan is not worth allowing
                canSubmit = uiState.picking !is ClanPicking.Create || uiState.selectedIds.isNotEmpty(),
                isSaving = uiState.isSaving,
                onSubmit = onSubmitPicking,
                onClear = onClearSelection,
                onCancel = onCancelPicking,
            )
        } else {
            ClanSectionHeader(
                clanCount = uiState.clans.size,
                expanded = uiState.preferences.showClans,
                onToggleExpanded = onToggleClansExpanded,
                onCreate = onCreateClan,
            )

            if (uiState.preferences.showClans) {
                ClanSection(
                    clans = uiState.clans,
                    onSelect = onSelectClan,
                    onEditMembers = onEditClanMembers,
                    onRename = onRenameClan,
                    onDelete = onDeleteClan,
                )
            }
        }

        // the whole list is already in hand, so this narrows what is on screen without a round trip
        FilterBar(
            filter = uiState.filter,
            sortBy = uiState.preferences.sortBy,
            onFilterChange = onFilterChange,
            onToggleSort = onToggleSort,
        )

        when {
            !uiState.hasAnyPeople -> {
                Message(stringResource(id = R.string.people_none_found))
            }

            uiState.people.isEmpty() && uiState.filters.isActive -> {
                NoFilterMatches(onClear = { onSetFilters(MediaFilters()) })
            }

            uiState.people.isEmpty() -> {
                Message(stringResource(id = R.string.people_no_matches))
            }

            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = MEDIA_GRID_ITEM_SIZE),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(PEOPLE_GRID_TAG),
                ) {
                    items(
                        uiState.people,
                        key = { person -> person.id },
                    ) { person ->
                        PersonCard(
                            person = person,
                            size = MEDIA_GRID_ITEM_SIZE,
                            showName = uiState.preferences.showNames,
                            showMediaCount = uiState.preferences.showMediaCounts,
                            onToggleFavorite = onToggleFavorite,
                            onSelect = if (uiState.isPicking) onToggleSelected else onSelectPerson,
                            selectable = uiState.isPicking,
                            selected = person.id in uiState.selectedIds,
                            // favoriting reorders the grid, which is the point of the mark - let the
                            // card slide to its new place rather than jump
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
@ReadOnlyComposable
private fun pickingTitle(picking: ClanPicking): String =
    when (picking) {
        is ClanPicking.Members -> stringResource(id = R.string.clan_picking_members, picking.clan.name)
        else -> stringResource(id = R.string.clan_picking_new)
    }

@Composable
private fun FilterBar(
    filter: String,
    sortBy: PersonSort,
    onFilterChange: (String) -> Unit,
    onToggleSort: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // the button shows what the ordering currently is rather than what tapping would switch it to,
    // which is the only reading that makes sense when the grid beside it is already in that order
    val sortDescription = when (sortBy) {
        PersonSort.Name -> stringResource(id = R.string.people_sort_by_name)
        PersonSort.MediaCount -> stringResource(id = R.string.people_sort_by_media_count)
    }

    val sortIconId = when (sortBy) {
        PersonSort.Name -> R.drawable.ic_sort_by_alpha
        PersonSort.MediaCount -> R.drawable.ic_sort_by_count
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        TextField(
            value = filter,
            onValueChange = onFilterChange,
            singleLine = true,
            label = { Text(text = stringResource(id = R.string.people_filter_hint)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            // only offered once there is something to clear, so an empty field stays uncluttered
            trailingIcon = if (filter.isEmpty()) {
                null
            } else {
                {
                    IconButton(onClick = { onFilterChange("") }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close),
                            contentDescription = stringResource(id = R.string.people_filter_clear),
                        )
                    }
                }
            },
            modifier = Modifier.weight(1f),
        )

        IconButton(onClick = onToggleSort) {
            Icon(
                painter = painterResource(id = sortIconId),
                contentDescription = sortDescription,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun Message(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontStyle = FontStyle.Italic,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PeopleScreenPreview() {
    PeopleScreen(
        uiState = PeopleUiState(
            people = listOf(
                Person(Uuid.random(), "Alice Anderson", null, 42, true),
                Person(Uuid.random(), "Bob Brown", null, 17, false),
                Person(Uuid.random(), "Carol Clark", null, 3, false),
            ),
            preferences = PeoplePreference(),
            isLoading = false,
            hasAnyPeople = true,
        ),
        onFilterChange = {},
        onSetFilters = {},
        onToggleSort = {},
        onToggleFavorite = {},
        onSelectPerson = {},
        onSelectClan = {},
        onCreateClan = {},
        onEditClanMembers = {},
        onRenameClan = {},
        onDeleteClan = {},
        onToggleSelected = {},
        onClearSelection = {},
        onSubmitPicking = {},
        onCancelPicking = {},
        onToggleClansExpanded = {},
    )
}

@Preview(showBackground = true)
@Composable
private fun PeopleScreenNoMatchesPreview() {
    PeopleScreen(
        uiState = PeopleUiState(
            people = emptyList(),
            filter = "zzz",
            isLoading = false,
            hasAnyPeople = true,
        ),
        onFilterChange = {},
        onSetFilters = {},
        onToggleSort = {},
        onToggleFavorite = {},
        onSelectPerson = {},
        onSelectClan = {},
        onCreateClan = {},
        onEditClanMembers = {},
        onRenameClan = {},
        onDeleteClan = {},
        onToggleSelected = {},
        onClearSelection = {},
        onSubmitPicking = {},
        onCancelPicking = {},
        onToggleClansExpanded = {},
    )
}

@Preview(showBackground = true)
@Composable
private fun PeopleScreenEmptyLibraryPreview() {
    PeopleScreen(
        uiState = PeopleUiState(isLoading = false, hasAnyPeople = false),
        onFilterChange = {},
        onSetFilters = {},
        onToggleSort = {},
        onToggleFavorite = {},
        onSelectPerson = {},
        onSelectClan = {},
        onCreateClan = {},
        onEditClanMembers = {},
        onRenameClan = {},
        onDeleteClan = {},
        onToggleSelected = {},
        onClearSelection = {},
        onSubmitPicking = {},
        onCancelPicking = {},
        onToggleClansExpanded = {},
    )
}
