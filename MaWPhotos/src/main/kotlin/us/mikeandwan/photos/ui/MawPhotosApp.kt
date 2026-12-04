package us.mikeandwan.photos.ui

import android.app.Activity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import us.mikeandwan.photos.authorization.AuthStatus
import us.mikeandwan.photos.authorization.ScopeAccess
import us.mikeandwan.photos.domain.models.NavigationArea
import us.mikeandwan.photos.domain.models.UserStatus
import us.mikeandwan.photos.ui.components.authorization.ReauthorizeDialog
import us.mikeandwan.photos.ui.components.navigation.NavigationRail
import us.mikeandwan.photos.ui.components.topbar.TopBar
import us.mikeandwan.photos.ui.navigation.EntryTopBars
import us.mikeandwan.photos.ui.navigation.NavigationState
import us.mikeandwan.photos.ui.navigation.Navigator
import us.mikeandwan.photos.ui.navigation.activeYear
import us.mikeandwan.photos.ui.navigation.feedSubject
import us.mikeandwan.photos.ui.navigation.navigationArea
import us.mikeandwan.photos.ui.navigation.rememberNavigationState
import us.mikeandwan.photos.ui.navigation.toEntries
import us.mikeandwan.photos.ui.screens.about.AboutNavKey
import us.mikeandwan.photos.ui.screens.about.about
import us.mikeandwan.photos.ui.screens.categories.CategoriesNavKey
import us.mikeandwan.photos.ui.screens.categories.categories
import us.mikeandwan.photos.ui.screens.category.category
import us.mikeandwan.photos.ui.screens.categoryItem.categoryItem
import us.mikeandwan.photos.ui.screens.inactiveUser.InactiveUserNavKey
import us.mikeandwan.photos.ui.screens.inactiveUser.inactiveUser
import us.mikeandwan.photos.ui.screens.login.LoginNavKey
import us.mikeandwan.photos.ui.screens.login.login
import us.mikeandwan.photos.ui.screens.mediaFeed.mediaFeed
import us.mikeandwan.photos.ui.screens.mediaFeedItem.mediaFeedItem
import us.mikeandwan.photos.ui.screens.people.PeopleNavKey
import us.mikeandwan.photos.ui.screens.people.people
import us.mikeandwan.photos.ui.screens.places.PlacesNavKey
import us.mikeandwan.photos.ui.screens.places.places
import us.mikeandwan.photos.ui.screens.random.RandomNavKey
import us.mikeandwan.photos.ui.screens.random.random
import us.mikeandwan.photos.ui.screens.randomItem.randomItem
import us.mikeandwan.photos.ui.screens.search.SearchNavKey
import us.mikeandwan.photos.ui.screens.search.search
import us.mikeandwan.photos.ui.screens.settings.SettingsNavKey
import us.mikeandwan.photos.ui.screens.settings.settings
import us.mikeandwan.photos.ui.screens.upload.UploadNavKey
import us.mikeandwan.photos.ui.screens.upload.upload
import us.mikeandwan.photos.ui.theme.MawPhotosTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
// the drawer is handed the view model so it collects the years, people and places it lists only while
// it is composed - open - rather than the whole app collecting them for a drawer that is mostly shut
@Suppress("ComposeViewModelForwarding")
@Composable
fun MawPhotosApp(
    modifier: Modifier = Modifier,
    vm: MawPhotosAppViewModel = hiltViewModel(),
) {
    val context = LocalContext.current

    val topLevelRoutes = remember {
        setOf(
            CategoriesNavKey(null),
            PeopleNavKey,
            PlacesNavKey(null),
            RandomNavKey,
            SearchNavKey(),
            SettingsNavKey,
            UploadNavKey,
            AboutNavKey,
            LoginNavKey,
            InactiveUserNavKey,
        )
    }

    val navigationState = rememberNavigationState(
        startRoute = CategoriesNavKey(null),
        topLevelRoutes = topLevelRoutes,
    )
    val navigator = remember { Navigator(navigationState) }

    val coroutineScope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    // only what the shell itself needs is read here.  the rail's lists and the top bar's state are
    // read by the composables that draw them, so a change to who is in the people list or what the
    // title says recomposes the rail or the bar rather than this whole function
    // the top bar each entry has asked for - the shell draws the current key's, see NavChrome
    val topBars = remember { EntryTopBars() }

    // derived rather than read whole, so the shell recomposes when this flips and not whenever the
    // title does
    val enableDrawerGestures by remember(topBars, navigationState) {
        derivedStateOf {
            topBars.stateFor(navigationState.currentKey).let { it.show && it.showAppIcon }
        }
    }
    val authStatus by vm.authenticationStatus.collectAsStateWithLifecycle()
    val userStatus by vm.userStatus.collectAsStateWithLifecycle()
    val showReauthorizePrompt by vm.showReauthorizePrompt.collectAsStateWithLifecycle()

    val appActions = rememberMawAppActions(
        vm = vm,
        navigator = navigator,
        drawerState = drawerState,
        navigationState = navigationState,
        coroutineScope = coroutineScope,
    )

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val activity = context as? Activity
        vm.handleIntent(activity?.intent)
    }

    LaunchedEffect(authStatus, userStatus, navigationState.topLevelRoute) {
        val currentRoute = navigationState.topLevelRoute

        if (authStatus is AuthStatus.RequiresAuthorization && currentRoute != LoginNavKey) {
            appActions.navigateToLogin()
        } else if (userStatus is UserStatus.Inactive && currentRoute != InactiveUserNavKey) {
            appActions.navigateToInactiveUser()
        }
    }

    LaunchedEffect(Unit) {
        vm.navigationEvents.collect { route ->
            appActions.navigate(route)
        }
    }

    // only while the app can be seen: a message that arrives in the background is dropped rather
    // than shown to nobody, and one already on screen goes when the app does
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            vm.errorsToDisplay.collect { message ->
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    // built once: the routes it maps never change, and a new provider on every recomposition is a
    // new lambda handed to every entry
    val entryProvider = remember {
        entryProvider {
            login()
            inactiveUser()
            about()
            categories()
            category()
            categoryItem()
            mediaFeed()
            mediaFeedItem()
            people()
            places()
            random()
            randomItem()
            search()
            settings()
            upload()
        }
    }

    MawPhotosTheme {
        CompositionLocalProvider(LocalMawAppActions provides appActions) {
            ModalNavigationDrawer(
                modifier = modifier,
                gesturesEnabled = enableDrawerGestures,
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        AppNavigationRail(vm = vm, appActions = appActions, navigationState = navigationState)
                    }
                },
            ) {
                Scaffold(
                    modifier = Modifier
                        .semantics { testTagsAsResourceId = true }
                        .nestedScroll(scrollBehavior.nestedScrollConnection)
                        // The drawer's built-in scrim only consumes taps (to close it), so swipe
                        // gestures fall through to the content below and drive pager / back
                        // navigation. While the drawer is open, swallow all pointer input on the
                        // content so the drawer behaves as a true modal.
                        .then(
                            if (drawerState.isOpen) {
                                Modifier.pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            awaitPointerEvent().changes.forEach { it.consume() }
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            },
                        ),
                    topBar = {
                        val topBarState = topBars.stateFor(navigationState.currentKey)

                        if (topBarState.show) {
                            TopBar(
                                scrollBehavior,
                                state = topBarState,
                                onExpandNavMenu = { appActions.openDrawer() },
                                onBackClicked = { navigator.goBack() },
                                onSearch = { appActions.navigateToSearch(it) },
                                onClearSearch = { vm.clearSearch() },
                            )
                        }
                    },
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Snackbar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                snackbarData = data,
                            )
                        }
                    },
                ) { innerPadding ->
                    NavDisplay(
                        modifier = Modifier
                            .padding(innerPadding)
                            .fillMaxSize(),
                        entries = navigationState.toEntries(entryProvider, topBars),
                        onBack = { appActions.back() },
                    )
                }

                // over whatever the app opened on, rather than tied to a screen: the people area
                // this restores is the one place it could not be shown from
                if (showReauthorizePrompt) {
                    ReauthorizeDialog(
                        onReauthorize = { vm.reauthorize(context) },
                        onDismiss = { vm.dismissReauthorizePrompt() },
                    )
                }
            }
        }
    }
}

/**
 * The rail inside the drawer, reading its own state.
 *
 * Kept apart from [MawPhotosApp] so the lists it shows - years, people, clans, countries, recent
 * searches - are only read here: the drawer's content stays composed while it is closed, and reading
 * them in the shell would recompose all of it every time one of them changed.
 */
@Composable
private fun AppNavigationRail(
    vm: MawPhotosAppViewModel,
    appActions: MawAppActions,
    navigationState: NavigationState,
) {
    val years by vm.years.collectAsStateWithLifecycle(initialValue = emptyList())
    val recentSearchTerms by vm.recentSearchTerms.collectAsStateWithLifecycle()
    val clans by vm.clans.collectAsStateWithLifecycle()
    val people by vm.people.collectAsStateWithLifecycle()
    val countries by vm.countries.collectAsStateWithLifecycle()

    // what to light up comes from the back stack - see NavChrome
    val navArea by remember(navigationState) {
        derivedStateOf { navigationState.currentKey?.navigationArea() ?: NavigationArea.Category }
    }
    val activeFeedSubject by remember(navigationState) {
        derivedStateOf { navigationState.currentKey?.feedSubject() }
    }
    val markedYear by remember(navigationState) {
        derivedStateOf {
            activeYear(navigationState.backStacks[navigationState.startRoute].orEmpty(), years)
        }
    }
    val faceRecognitionAccess by vm.faceRecognitionAccess.collectAsStateWithLifecycle()

    NavigationRail(
        activeArea = navArea,
        // hidden outright when the API will refuse everything behind it - see
        // AuthService.faceRecognitionAccess.  Unknown leaves it showing, so a
        // scope check that has not answered yet cannot blink the entry away.
        showPeople = faceRecognitionAccess != ScopeAccess.Denied,
        years = years,
        activeYear = markedYear,
        clans = clans,
        people = people,
        countries = countries,
        activeFeedSubject = activeFeedSubject,
        recentSearchTerms = recentSearchTerms,
        // the drawer is the UI's to close - the view model has no business holding its state
        clearRandomPhotos = {
            vm.clearRandomPhotos()
            appActions.closeDrawer()
        },
        removeSearchTerm = vm::removeSearchTerm,
        clearSearchHistory = vm::clearSearchHistory,
        navigateToCategories = { appActions.navigateToCategories(null) },
        navigateToCategoriesByYear = { appActions.navigateToCategories(it) },
        navigateToPeople = { appActions.navigateToPeople() },
        navigateToPlaces = { appActions.navigateToPlaces() },
        navigateToPlace = { appActions.navigateToPlace(it) },
        navigateToMediaFeed = { appActions.navigateToMediaFeed(it) },
        navigateToRandom = { appActions.navigateToRandom() },
        navigateToSearch = { appActions.navigateToSearch() },
        navigateToSearchWithTerm = { appActions.navigateToSearch(it) },
        navigateToSettings = { appActions.navigateToSettings() },
        navigateToUpload = { appActions.navigateToUpload() },
        navigateToAbout = { appActions.navigateToAbout() },
    )
}
