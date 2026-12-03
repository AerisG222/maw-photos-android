package us.mikeandwan.photos.ui.components.topbar

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import us.mikeandwan.photos.R

/**
 * The search field in the top bar, typed into where it sits.
 *
 * Drawn as the collapsed look of a material search bar rather than with SearchBar itself: the
 * current SearchBar keeps the keyboard away from its collapsed field and expects typing to happen
 * in an expanded search view, which this bar does not have.
 */
@Composable
fun TopSearchBar(
    initialSearchTerm: String,
    onSearch: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchTerm = rememberTextFieldState(initialSearchTerm)

    LaunchedEffect(initialSearchTerm) {
        searchTerm.setTextAndPlaceCursorAtEnd(initialSearchTerm)
    }

    fun search(term: String) {
        keyboardController?.hide()
        onSearch(term)
    }

    fun clear() {
        searchTerm.clearText()
        onClear()
    }

    val containerColor = SearchBarDefaults.colors().containerColor

    Surface(
        shape = SearchBarDefaults.inputFieldShape,
        color = containerColor,
        contentColor = contentColorFor(containerColor),
        tonalElevation = SearchBarDefaults.TonalElevation,
        shadowElevation = SearchBarDefaults.ShadowElevation,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(top = 8.dp, bottom = 8.dp),
    ) {
        SearchInputField(
            state = searchTerm,
            onSearch = { search(it) },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // only offered once there is something to clear, so an empty bar stays
                    // uncluttered
                    if (searchTerm.text.isNotEmpty()) {
                        IconButton(
                            modifier = Modifier.size(32.dp),
                            onClick = { clear() },
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = stringResource(R.string.search_clear),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    IconButton(
                        modifier = Modifier.size(32.dp),
                        onClick = { search(searchTerm.text.toString()) },
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = stringResource(R.string.search_icon_description),
                            alignment = Alignment.Center,
                            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            },
        )
    }
}

@Preview
@Composable
private fun SearchBarPreview() {
    TopSearchBar(
        initialSearchTerm = "Search",
        onSearch = {},
        onClear = {},
    )
}
