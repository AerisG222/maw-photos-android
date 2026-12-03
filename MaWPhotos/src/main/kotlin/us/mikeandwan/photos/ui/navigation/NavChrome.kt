package us.mikeandwan.photos.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavKey
import us.mikeandwan.photos.domain.models.MediaFeedSubject
import us.mikeandwan.photos.domain.models.NavigationArea
import us.mikeandwan.photos.ui.components.topbar.TopBarState
import us.mikeandwan.photos.ui.screens.about.AboutNavKey
import us.mikeandwan.photos.ui.screens.categories.CategoriesNavKey
import us.mikeandwan.photos.ui.screens.category.CategoryNavKey
import us.mikeandwan.photos.ui.screens.categoryItem.CategoryItemNavKey
import us.mikeandwan.photos.ui.screens.inactiveUser.InactiveUserNavKey
import us.mikeandwan.photos.ui.screens.login.LoginNavKey
import us.mikeandwan.photos.ui.screens.mediaFeed.ClanMediaNavKey
import us.mikeandwan.photos.ui.screens.mediaFeed.PersonMediaNavKey
import us.mikeandwan.photos.ui.screens.mediaFeed.PlaceMediaNavKey
import us.mikeandwan.photos.ui.screens.mediaFeedItem.ClanMediaItemNavKey
import us.mikeandwan.photos.ui.screens.mediaFeedItem.PersonMediaItemNavKey
import us.mikeandwan.photos.ui.screens.mediaFeedItem.PlaceMediaItemNavKey
import us.mikeandwan.photos.ui.screens.people.PeopleNavKey
import us.mikeandwan.photos.ui.screens.places.PlacesNavKey
import us.mikeandwan.photos.ui.screens.random.RandomNavKey
import us.mikeandwan.photos.ui.screens.randomItem.RandomItemNavKey
import us.mikeandwan.photos.ui.screens.search.SearchNavKey
import us.mikeandwan.photos.ui.screens.settings.SettingsNavKey
import us.mikeandwan.photos.ui.screens.upload.UploadNavKey

/*
   What the app's chrome - the rail and the top bar - shows, read from the back stack rather than
   pushed by the screens.

   Everything here is a function of the entry on top of the current stack, which is what
   NavigationState.currentKey already answers.  Asking that, instead of having each entry announce
   itself from its effects, is what lets a predictive back gesture preview the entry underneath
   without touching the chrome: being composed is not being current, and only the current key is
   ever read.  A cancelled gesture therefore has nothing to undo, and a completed one has nothing to
   replay.
 */

/**
 * The area of the app a key belongs to, which is what the rail lights up.
 *
 * Decided by what the key is, not by which stack it sits on: a category opened from search is still
 * a category, and the rail shows the years around it the way it would anywhere else. A feed or a
 * pager over a person, a clan or a place belongs to the area that subject is browsed from.
 */
fun NavKey.navigationArea(): NavigationArea =
    when (this) {
        is CategoriesNavKey, is CategoryNavKey, is CategoryItemNavKey -> NavigationArea.Category

        is PeopleNavKey,
        is PersonMediaNavKey,
        is ClanMediaNavKey,
        is PersonMediaItemNavKey,
        is ClanMediaItemNavKey,
        -> NavigationArea.People

        is PlacesNavKey, is PlaceMediaNavKey, is PlaceMediaItemNavKey -> NavigationArea.Place

        is RandomNavKey, is RandomItemNavKey -> NavigationArea.Random

        is SearchNavKey -> NavigationArea.Search

        is SettingsNavKey -> NavigationArea.Settings

        is AboutNavKey -> NavigationArea.About

        is UploadNavKey -> NavigationArea.Upload

        is LoginNavKey, is InactiveUserNavKey -> NavigationArea.Login

        else -> NavigationArea.Category
    }

/**
 * The person, clan or place a key is showing the media of, for the rail to mark among the rest of
 * its kind - or null for the listings they are chosen from, and for everything else.
 */
fun NavKey.feedSubject(): MediaFeedSubject? =
    when (this) {
        is PersonMediaNavKey -> MediaFeedSubject.Person(personId)
        is PersonMediaItemNavKey -> MediaFeedSubject.Person(personId)
        is ClanMediaNavKey -> MediaFeedSubject.Clan(clanId)
        is ClanMediaItemNavKey -> MediaFeedSubject.Clan(clanId)
        is PlaceMediaNavKey -> MediaFeedSubject.Place(placeId)
        is PlaceMediaItemNavKey -> MediaFeedSubject.Place(placeId)
        else -> null
    }

/**
 * The year the rail marks in its list of years.
 *
 * Read from the categories stack rather than the current one, so a category opened from anywhere
 * leaves the year the user was last browsing marked. A key without a year is the most recent one,
 * which is what the categories screen shows for it; -1 marks nothing, while no years are known.
 */
fun activeYear(
    categoriesStack: List<NavKey>,
    years: List<Int>,
): Int =
    categoriesStack
        .filterIsInstance<CategoriesNavKey>()
        .lastOrNull { it.year != null }
        ?.year
        ?: years.maxOrNull()
        ?: -1

/**
 * The top bar each entry on the back stack has asked for.
 *
 * Every composed entry may say what it wants, but the shell only ever draws the one belonging to
 * [NavigationState.currentKey]. An entry's state goes when the entry leaves composition - popped, or
 * its area left - and is said again by the entry's own effects if it comes back.
 */
@Stable
class EntryTopBars {
    // the owner is the composition that published, so an entry disposing late cannot withdraw a
    // state that another entry for an equal key has since put in its place
    private val states = mutableStateMapOf<NavKey, Pair<Any, TopBarState>>()

    // what was last drawn, for an entry that has not said anything yet - a pager waiting on the name
    // of its category, say - so the bar holds what it had rather than blanking until it does
    private var lastShown = TopBarState()

    internal fun publish(
        key: NavKey,
        owner: Any,
        state: TopBarState,
    ) {
        states[key] = owner to state
    }

    internal fun withdraw(
        key: NavKey,
        owner: Any,
    ) {
        if (states[key]?.first === owner) {
            states.remove(key)
        }
    }

    /** What the bar should show while [key] is current. */
    fun stateFor(key: NavKey?): TopBarState {
        val state = key?.let { states[it]?.second } ?: return lastShown

        lastShown = state

        return state
    }
}

/** How an entry says what the top bar should show while it is the one on screen. */
fun interface EntryTopBar {
    fun update(state: TopBarState)
}

// a deliberate composition local: provided once per app or per entry and read deep in the tree,
// where threading it through every screen's parameters would only add noise
@Suppress("ComposeCompositionLocalUsage")
val LocalEntryTopBar = staticCompositionLocalOf<EntryTopBar> {
    error("No EntryTopBar provided - only an entry on the back stack can ask for a top bar")
}

@Composable
internal fun ProvideEntryTopBar(
    key: NavKey,
    topBars: EntryTopBars,
    content: @Composable () -> Unit,
) {
    val owner = remember { Any() }
    val topBar = remember(key, topBars) { EntryTopBar { topBars.publish(key, owner, it) } }

    DisposableEffect(key, topBars) {
        onDispose { topBars.withdraw(key, owner) }
    }

    CompositionLocalProvider(LocalEntryTopBar provides topBar, content = content)
}
