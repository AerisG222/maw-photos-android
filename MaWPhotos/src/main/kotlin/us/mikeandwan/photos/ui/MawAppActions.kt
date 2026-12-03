package us.mikeandwan.photos.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavKey
import kotlin.uuid.Uuid
import us.mikeandwan.photos.domain.models.MediaFeedSubject
import us.mikeandwan.photos.domain.models.MediaFilters

interface MawAppActions {
    // what the rail and the top bar show is not set from here: the rail reads it from the back stack,
    // and an entry asks for its top bar through LocalEntryTopBar - see NavChrome
    fun openDrawer()

    fun closeDrawer()

    // Navigation (Generic)
    fun navigate(route: NavKey)

    // Navigation (Specific)
    fun navigateToAbout()

    fun navigateToCategories(year: Int? = null)

    fun navigateToCategory(categoryId: Uuid)

    fun navigateToCategoryItem(
        categoryId: Uuid,
        mediaId: Uuid,
        filters: MediaFilters = MediaFilters(),
    )

    fun navigateToInactiveUser()

    fun navigateToLogin()

    fun navigateToPeople()

    /** Opens the place tree where it was last left, the way the rail's other entries do. */
    fun navigateToPlaces()

    /**
     * Moves to one level of the place tree, the root when [placeId] is null.
     *
     * A level already on the stack is unwound to rather than pushed again, which is what makes the
     * breadcrumb a way back rather than a way deeper.
     */
    fun navigateToPlace(placeId: Uuid?)

    fun navigateToMediaFeed(subject: MediaFeedSubject)

    fun navigateToMediaFeedItem(
        subject: MediaFeedSubject,
        mediaId: Uuid,
    )

    fun navigateToRandom()

    fun navigateToRandomItem(mediaId: Uuid)

    fun navigateToSearch(searchTerm: String? = null)

    fun navigateToSettings()

    fun navigateToUpload()

    fun back()
}

// a deliberate composition local: provided once per app or per entry and read deep in the tree,
// where threading it through every screen's parameters would only add noise
@Suppress("ComposeCompositionLocalUsage")
val LocalMawAppActions = staticCompositionLocalOf<MawAppActions> {
    error("No MawAppActions provided")
}
