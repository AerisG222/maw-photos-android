package us.mikeandwan.photos.ui.screens.mediaFeed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hoc081098.flowext.combine
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import us.mikeandwan.photos.domain.CategoryPreferenceRepository
import us.mikeandwan.photos.domain.CategoryRepository
import us.mikeandwan.photos.domain.ClanRepository
import us.mikeandwan.photos.domain.MediaFeed
import us.mikeandwan.photos.domain.MediaFeedRepository
import us.mikeandwan.photos.domain.PeoplePreferenceRepository
import us.mikeandwan.photos.domain.PeopleRepository
import us.mikeandwan.photos.domain.PlacePreferenceRepository
import us.mikeandwan.photos.domain.PlaceRepository
import us.mikeandwan.photos.domain.models.Category
import us.mikeandwan.photos.domain.models.CategoryLabels
import us.mikeandwan.photos.domain.models.CategoryPreference
import us.mikeandwan.photos.domain.models.ExternalCallStatus
import us.mikeandwan.photos.domain.models.Media
import us.mikeandwan.photos.domain.models.MediaFeedFilter
import us.mikeandwan.photos.domain.models.MediaFeedSubject
import us.mikeandwan.photos.domain.models.MediaFilters
import us.mikeandwan.photos.domain.models.PlaceAncestor
import us.mikeandwan.photos.domain.services.MediaFavoriteService
import us.mikeandwan.photos.ui.components.mediagrid.MediaGridItem
import us.mikeandwan.photos.ui.shared.toMediaGridItem

data class MediaFeedUiState(
    // the subject's name, which is what the top bar is titled with.  empty until the listing it
    // comes from has been read, which is why the route waits for it rather than titling the screen
    // with a placeholder.
    val title: String = "",
    // where in the place tree the subject sits, for the breadcrumb above the listing.  empty for a
    // person or a clan, who are not anywhere in it.
    val placeChain: List<PlaceAncestor> = emptyList(),
    val gridItems: List<MediaGridItem<Media>> = emptyList(),
    val filters: MediaFilters = MediaFilters(),
    val isShuffled: Boolean = false,
    // whether the categories the subject turns up in are being listed rather than the media itself
    val showCategories: Boolean = false,
    val categories: List<Category> = emptyList(),
    // the same categories as tiles, labelled the way the toggles ask.  built here rather than by the
    // screen so a recomposition does not rebuild every tile and its label.
    val categoryGridItems: List<MediaGridItem<Category>> = emptyList(),
    // the categories are drawn the way the rest of the app draws categories, so whoever prefers a
    // list of them to a wall of teasers gets one here too
    val categoryPreference: CategoryPreference = CategoryPreference(),
    // what each of those categories says about itself beyond its teaser
    val categoryLabels: CategoryLabels = CategoryLabels(),
    // both of these describe whichever listing is on screen, so the screen does not have to ask
    // which one it is showing before it can page or say there is nothing here
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    // told apart from loading so the screen can say there is nothing here rather than spin forever
    val isEmpty: Boolean = false,
    // whichever listing is on screen stopped at a page that failed, and waits to be asked again
    val loadFailed: Boolean = false,
)

// what the screen says about the subject itself rather than about its media, folded together so the
// state above can still be built in one combine
private data class SubjectHeading(
    val title: String = "",
    val placeChain: List<PlaceAncestor> = emptyList(),
)

// the categories, how their tiles are labelled, and the tiles themselves - travelling together so the
// tiles are only rebuilt when one of the first two changes, not whenever paging or loading does
private data class CategoryItems(
    val categories: List<Category> = emptyList(),
    val labels: CategoryLabels = CategoryLabels(),
    val gridItems: List<MediaGridItem<Category>> = emptyList(),
)

// the parts of the categories listing, folded together so the state above can be built in one
// combine rather than two
private data class CategoryListing(
    val categories: List<Category> = emptyList(),
    val gridItems: List<MediaGridItem<Category>> = emptyList(),
    val hasMore: Boolean = false,
    val preference: CategoryPreference = CategoryPreference(),
    val labels: CategoryLabels = CategoryLabels(),
    val loadFailed: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MediaFeedViewModel
    @Inject
    constructor(
        private val mediaFeedRepository: MediaFeedRepository,
        private val peopleRepository: PeopleRepository,
        private val clanRepository: ClanRepository,
        private val placeRepository: PlaceRepository,
        private val categoryRepository: CategoryRepository,
        private val peoplePreferenceRepository: PeoplePreferenceRepository,
        private val placePreferenceRepository: PlacePreferenceRepository,
        categoryPreferenceRepository: CategoryPreferenceRepository,
        private val mediaFavoriteService: MediaFavoriteService,
    ) : ViewModel() {
        private val _subject = MutableStateFlow<MediaFeedSubject?>(null)
        private val _isLoading = MutableStateFlow(true)
        private val _feed = MutableStateFlow<MediaFeed?>(null)
        private var feedJob: Job? = null

        val uiState: StateFlow<MediaFeedUiState>

        // read from whatever the subject was listed in rather than fetched on its own: those
        // listings are already held, and taking the name from there means a rename or a favorite
        // toggle made elsewhere is reflected here without asking again
        private val title = _subject
            .flatMapLatest { subject ->
                when (subject) {
                    null -> flowOf("")

                    is MediaFeedSubject.Person -> peopleRepository.people.map { people ->
                        people.firstOrNull { it.id == subject.personId }?.name ?: ""
                    }

                    is MediaFeedSubject.Clan -> clanRepository.clans.map { clans ->
                        clans.firstOrNull { it.id == subject.clanId }?.name ?: ""
                    }

                    is MediaFeedSubject.Place -> placeRepository.placesById.map { places ->
                        places[subject.placeId]?.name ?: ""
                    }
                }
            }.stateIn(viewModelScope, WhileSubscribed(5000), "")

    /*
       The chain of places above and including the one being browsed.

       Drawn over the feed as well as over the browse because a place with nothing inside it
       opens its photographs directly - so for a city this is the only place the chain above it
       is ever shown.  Failures are simply never emitted: the strip is a convenience over a feed
       that is already on screen, and the browse says the same thing about a place that cannot
       be read.
     */
        private val placeChain = _subject
            .flatMapLatest { subject ->
                when (subject) {
                    is MediaFeedSubject.Place -> {
                        placeRepository
                            .getAncestors(subject.placeId)
                            .filterIsInstance<ExternalCallStatus.Success<List<PlaceAncestor>>>()
                            .map { it.result }
                    }

                    else -> {
                        flowOf(emptyList())
                    }
                }
            }.stateIn(viewModelScope, WhileSubscribed(5000), emptyList())

    /*
       Whether the listed categories carry their year and their title.

       Read from whichever area the subject belongs to, and written back the same way - the two
       areas share this feed but are read differently, so a choice made while walking a country is
       not one made about a person.
     */
        private val categoryLabels = _subject
            .flatMapLatest { subject ->
                when (subject) {
                    is MediaFeedSubject.Place -> {
                        placePreferenceRepository
                            .getPlacePreference()
                            .map { CategoryLabels(it.showCategoryYear, it.showCategoryTitle) }
                    }

                    else -> {
                        peoplePreferenceRepository
                            .getPeoplePreference()
                            .map { CategoryLabels(it.showCategoryYear, it.showCategoryTitle) }
                    }
                }
            }

        // every place read so far, which is where the breadcrumb finds its covers.  drilling to a
        // place populated it on the way through; a cold start into a feed holds only the place
        // itself, and the strip draws an icon for the rest.
        val knownPlaces = placeRepository.placesById

        private val subjectHeading = combine(title, placeChain) { title, chain ->
            SubjectHeading(title, chain)
        }

        init {
            val categoryItems = combine(
                fromFeed { it.categories },
                categoryLabels,
            ) { categories, labels ->
                CategoryItems(
                    categories = categories,
                    labels = labels,
                    gridItems = categories.map { it.toMediaGridItem(label = it.gridLabel(labels)) },
                )
            }

            // kotlinx's combine here - flowext's overloads start at six flows
            val categoryListing = combine(
                categoryItems,
                fromFeed { it.hasMoreCategories },
                categoryPreferenceRepository.getCategoryPreference(),
                fromFeed { it.categoriesLoadFailed },
            ) { items, hasMore, preference, loadFailed ->
                CategoryListing(items.categories, items.gridItems, hasMore, preference, items.labels, loadFailed)
            }

            // mapped on their own rather than inside the combine below, which runs again for every
            // loading flag and preference that changes - rebuilding every tile each time
            val mediaGridItems = fromFeed { it.media }.map { media -> media.map { it.toMediaGridItem() } }

            // flowext's combine rather than the one in kotlinx: the typed overloads there stop at
            // five flows, and this state has more parts than that
            uiState = combine(
                mediaGridItems,
                fromFeed { it.hasMore },
                fromFeed { it.filter },
                mediaFeedRepository.showCategories,
                categoryListing,
                subjectHeading,
                _isLoading,
                fromFeed { it.mediaLoadFailed },
            ) { gridItems, hasMore, filter, showCategories, categoryListing, heading, isLoading, mediaLoadFailed ->
                // whichever listing is on screen is the one the loading, empty and paging flags
                // are about
                val isListingEmpty = when {
                    showCategories -> categoryListing.categories.isEmpty()
                    else -> gridItems.isEmpty()
                }

                MediaFeedUiState(
                    title = heading.title,
                    placeChain = heading.placeChain,
                    gridItems = gridItems,
                    filters = filter.mediaFilters,
                    isShuffled = filter.seed != null,
                    showCategories = showCategories,
                    categories = categoryListing.categories,
                    categoryGridItems = categoryListing.gridItems,
                    categoryPreference = categoryListing.preference,
                    categoryLabels = categoryListing.labels,
                    hasMore = if (showCategories) categoryListing.hasMore else hasMore,
                    isLoading = isLoading && isListingEmpty,
                    isEmpty = !isLoading && isListingEmpty,
                    loadFailed = if (showCategories) categoryListing.loadFailed else mediaLoadFailed,
                )
            }.stateIn(viewModelScope, WhileSubscribed(5000), MediaFeedUiState())
        }

        fun initState(subject: MediaFeedSubject) {
            if (_subject.value == subject) {
                return
            }

            _subject.update { subject }

            feedJob?.cancel()
            feedJob = viewModelScope.launch {
                val savedOptions = mediaFeedRepository.savedOptions(subject)
                val feed = mediaFeedRepository.acquire(subject)

                _feed.update { feed }

                // the pager can have opened this feed first, so what is saved may have changed since
                // it was started.  settled before the first page is asked for so that page is not
                // thrown away.
                feed.setFilter(feed.filter.value.withOptions(savedOptions.first()))

                ensureSubjectIsNamed(subject)
                loadNextPage()

                // which listing is being browsed is shared between feeds, so this one can come back
                // from another feed to a listing it has never been asked for
                launch {
                    mediaFeedRepository.showCategories
                        .drop(1)
                        .collect { showCategories -> startListing(feed, showCategories) }
                }

                savedOptions.collect { options ->
                    applyFilter { it.withOptions(options) }
                }
            }
        }

        override fun onCleared() {
            _feed.value?.let { mediaFeedRepository.release(it.subject) }
        }

        fun loadNextPage() {
            val feed = _feed.value ?: return

            viewModelScope.launch {
                val listing = when {
                    mediaFeedRepository.showCategories.value -> feed.loadNextPageOfCategories()
                    else -> feed.loadNextPage()
                }

                listing.collect { status ->
                    if (status !is ExternalCallStatus.Loading) {
                        _isLoading.update { false }
                    }
                }

                // a call the repository declined - already loading, or nothing more to fetch -
                // emits nothing at all, which must still clear the initial loading state
                _isLoading.update { false }
            }
        }

        fun retryLoad() {
            val feed = _feed.value ?: return

            viewModelScope.launch {
                _isLoading.update { true }

                val listing = when {
                    mediaFeedRepository.showCategories.value -> feed.retryLoadNextPageOfCategories()
                    else -> feed.retryLoadNextPage()
                }

                listing.collect { }

                _isLoading.update { false }
            }
        }

        /**
         * Switches between the media the subject appears in and the categories it sits in.
         *
         * Each listing keeps what it has already accumulated, so switching back and forth costs a
         * request only the first time each is asked for.
         */
        fun setShowCategories(showCategories: Boolean) {
            mediaFeedRepository.setShowCategories(showCategories)
        }

        /**
         * Turns the year or the title on the listed categories on and off, for the area this feed is
         * being browsed from.
         *
         * Saved rather than held, so this and the switch on the settings screen are the one setting.
         * Nothing is refetched: it changes what a category says about itself, not which ones came back,
         * so the accumulated pages stand.
         */
        fun setShowCategoryYear(showYear: Boolean) {
            viewModelScope.launch {
                when (_subject.value) {
                    is MediaFeedSubject.Place -> placePreferenceRepository.setShowCategoryYear(showYear)
                    else -> peoplePreferenceRepository.setShowCategoryYear(showYear)
                }
            }
        }

        fun setShowCategoryTitle(showTitle: Boolean) {
            viewModelScope.launch {
                when (_subject.value) {
                    is MediaFeedSubject.Place -> placePreferenceRepository.setShowCategoryTitle(showTitle)
                    else -> peoplePreferenceRepository.setShowCategoryTitle(showTitle)
                }
            }
        }

        // saved rather than applied: what is saved comes back through the collection in [initState],
        // so the menu here and the settings screen are the one setting
        fun setFilters(filters: MediaFilters) {
            val subject = _subject.value ?: return

            viewModelScope.launch {
                mediaFeedRepository.saveFilters(subject, filters)
            }
        }

        // saved as a flag, the same way as the filters.  the seed is drawn when it comes back, and
        // held for the life of the shuffle - see MediaFeedFilter for why it has to be
        fun setShuffled(isShuffled: Boolean) {
            val subject = _subject.value ?: return

            viewModelScope.launch {
                mediaFeedRepository.saveShuffled(subject, isShuffled)
            }
        }

        fun toggleFavorite(media: Media) {
            viewModelScope.launch {
                val isFavorite = mediaFavoriteService.setIsFavorite(media, !media.isFavorite)

                mediaFeedRepository.updateMedia(media.copy(isFavorite = isFavorite))
            }
        }

        fun toggleCategoryFavorite(category: Category) {
            viewModelScope.launch {
                categoryRepository
                    .setFavorite(category.id, !category.isFavorite)
                    .filterIsInstance<ExternalCallStatus.Success<Category>>()
                    .catch { e -> Timber.e(e) }
                    // the answer describes the category on its own terms and knows nothing of the
                    // person it was listed for, so only the flag that was asked to change is taken
                    // from it - the count of their media in it is left as it was
                    .collect { status ->
                        _feed.value?.updateCategory(
                            category.copy(isFavorite = status.result.isFavorite),
                        )
                    }
            }
        }

        private fun applyFilter(update: (MediaFeedFilter) -> MediaFeedFilter) {
            val feed = _feed.value ?: return
            val next = update(feed.filter.value)

            if (next == feed.filter.value) {
                return
            }

            _isLoading.update { true }
            feed.setFilter(next)

            loadNextPage()
        }

        // asked for only when nothing has been: each listing keeps what it has accumulated, so
        // switching back and forth costs a request only the first time
        private fun startListing(
            feed: MediaFeed,
            showCategories: Boolean,
        ) {
            if (!feed.hasStartedListing(showCategories)) {
                _isLoading.update { true }

                loadNextPage()
            }
        }

        private fun <T> fromFeed(select: (MediaFeed) -> Flow<T>): Flow<T> = _feed.filterNotNull().flatMapLatest(select)

        // the name comes from a listing this screen may have been opened without: a cold start
        // restoring straight into a feed holds none of them yet
        private fun ensureSubjectIsNamed(subject: MediaFeedSubject) {
            viewModelScope.launch {
                when (subject) {
                    is MediaFeedSubject.Person -> peopleRepository.getPeople().collect { }

                    is MediaFeedSubject.Clan -> clanRepository.getClans().collect { }

                    // one place rather than a listing: the tree is drilled through a level at a
                    // time, so there is no one list a place is always found in
                    is MediaFeedSubject.Place -> placeRepository.getPlace(subject.placeId).collect { }
                }
            }
        }
    }

/**
 * What a category tile says it is, or null when the toggles have turned both halves off.
 *
 * The year leads, the way it reads on a folder: "2024 - A Long Weekend Away".
 */
private fun Category.gridLabel(labels: CategoryLabels): String? =
    listOfNotNull(
        year.takeIf { labels.showYear }?.toString(),
        name.takeIf { labels.showTitle },
    ).joinToString(" - ")
        .ifEmpty { null }
