package us.mikeandwan.photos.ui.navigation

import kotlin.uuid.Uuid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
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

class NavChromeTest {
    private val id = Uuid.random()
    private val mediaId = Uuid.random()

    @Test
    fun `every key lights up the area it belongs to`() {
        val expected = mapOf(
            CategoriesNavKey(2024) to NavigationArea.Category,
            CategoryNavKey(id) to NavigationArea.Category,
            CategoryItemNavKey(id, mediaId) to NavigationArea.Category,
            PeopleNavKey to NavigationArea.People,
            PersonMediaNavKey(id) to NavigationArea.People,
            ClanMediaNavKey(id) to NavigationArea.People,
            PersonMediaItemNavKey(id, mediaId) to NavigationArea.People,
            ClanMediaItemNavKey(id, mediaId) to NavigationArea.People,
            PlacesNavKey() to NavigationArea.Place,
            PlaceMediaNavKey(id) to NavigationArea.Place,
            PlaceMediaItemNavKey(id, mediaId) to NavigationArea.Place,
            RandomNavKey to NavigationArea.Random,
            RandomItemNavKey(mediaId) to NavigationArea.Random,
            SearchNavKey("beach") to NavigationArea.Search,
            SettingsNavKey to NavigationArea.Settings,
            AboutNavKey to NavigationArea.About,
            UploadNavKey to NavigationArea.Upload,
            LoginNavKey to NavigationArea.Login,
            InactiveUserNavKey to NavigationArea.Login,
        )

        expected.forEach { (key, area) -> assertEquals(key.toString(), area, key.navigationArea()) }
    }

    @Test
    fun `a feed or pager over a subject marks that subject, and nothing else marks one`() {
        assertEquals(MediaFeedSubject.Person(id), PersonMediaNavKey(id).feedSubject())
        assertEquals(MediaFeedSubject.Person(id), PersonMediaItemNavKey(id, mediaId).feedSubject())
        assertEquals(MediaFeedSubject.Clan(id), ClanMediaNavKey(id).feedSubject())
        assertEquals(MediaFeedSubject.Clan(id), ClanMediaItemNavKey(id, mediaId).feedSubject())
        assertEquals(MediaFeedSubject.Place(id), PlaceMediaNavKey(id).feedSubject())
        assertEquals(MediaFeedSubject.Place(id), PlaceMediaItemNavKey(id, mediaId).feedSubject())

        // the listings they are chosen from are nobody and nowhere in particular
        assertNull(PeopleNavKey.feedSubject())
        assertNull(PlacesNavKey(id).feedSubject())
        assertNull(CategoryNavKey(id).feedSubject())
    }

    @Test
    fun `the marked year is the last one asked for on the categories stack`() {
        val years = listOf(2022, 2023, 2024)
        val stack = listOf(CategoriesNavKey(null), CategoriesNavKey(2022), CategoryNavKey(id))

        assertEquals(2022, activeYear(stack, years))
    }

    @Test
    fun `with no year asked for the most recent is marked, and nothing while none are known`() {
        val stack = listOf(CategoriesNavKey(null), CategoryNavKey(id))

        assertEquals(2024, activeYear(stack, listOf(2022, 2024, 2023)))
        assertEquals(-1, activeYear(stack, emptyList()))
    }

    @Test
    fun `the bar shows what the current entry asked for, whatever another entry says`() {
        val topBars = EntryTopBars()
        val upload = TopBarState(title = "Upload Queue")

        topBars.publish(UploadNavKey, Any(), upload)
        // the categories entry finishing its load late, after the upload screen came up over it
        topBars.publish(CategoriesNavKey(null), Any(), TopBarState(title = "2024"))

        assertEquals(upload, topBars.stateFor(UploadNavKey))
    }

    @Test
    fun `an entry yet to ask for anything keeps the bar that was showing`() {
        val topBars = EntryTopBars()
        val category = TopBarState(title = "Beach Day")

        topBars.publish(CategoryNavKey(id), Any(), category)
        topBars.stateFor(CategoryNavKey(id))

        assertEquals(category, topBars.stateFor(CategoryItemNavKey(id, mediaId)))
    }

    @Test
    fun `only the entry that published can withdraw what it asked for`() {
        val topBars = EntryTopBars()
        val old = Any()
        val new = Any()
        val state = TopBarState(title = "Random")

        topBars.publish(RandomNavKey, old, TopBarState(title = "stale"))
        topBars.publish(RandomNavKey, new, state)
        topBars.withdraw(RandomNavKey, old)

        assertEquals(state, topBars.stateFor(RandomNavKey))

        val about = TopBarState(title = "About")

        topBars.withdraw(RandomNavKey, new)
        topBars.publish(AboutNavKey, Any(), about)
        topBars.stateFor(AboutNavKey)

        // gone, so the bar holds the last thing it drew rather than this entry's old state
        assertEquals(about, topBars.stateFor(RandomNavKey))
    }
}
