package us.mikeandwan.photos.ui.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted.Companion.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import us.mikeandwan.photos.authorization.AuthService
import us.mikeandwan.photos.authorization.ScopeAccess
import us.mikeandwan.photos.data.database.DeveloperLog
import us.mikeandwan.photos.data.repository.CategoryPreferenceRepository
import us.mikeandwan.photos.data.repository.ErrorRepository
import us.mikeandwan.photos.data.repository.FileStorageRepository
import us.mikeandwan.photos.data.repository.MediaPreferenceRepository
import us.mikeandwan.photos.data.repository.NotificationPreferenceRepository
import us.mikeandwan.photos.data.repository.PeoplePreferenceRepository
import us.mikeandwan.photos.data.repository.PlacePreferenceRepository
import us.mikeandwan.photos.data.repository.RandomPreferenceRepository
import us.mikeandwan.photos.data.repository.SearchPreferenceRepository
import us.mikeandwan.photos.domain.models.CategoryDisplayType
import us.mikeandwan.photos.domain.models.CategoryPreference
import us.mikeandwan.photos.domain.models.MediaFilters
import us.mikeandwan.photos.domain.models.PeoplePreference
import us.mikeandwan.photos.domain.models.PlacePreference
import us.mikeandwan.photos.domain.models.SearchPreference

data class SettingsUiState(
    val notificationDoNotify: Boolean = false,
    val notificationDoVibrate: Boolean = true,
    val categoryDisplayType: CategoryDisplayType = CategoryDisplayType.Grid,
    val categoryFilters: MediaFilters = MediaFilters(),
    val mediaFilters: MediaFilters = MediaFilters(),
    val photoSlideshowInterval: Int = 3,
    val randomSlideshowInterval: Int = 3,
    val randomShowWidgetInfo: Boolean = true,
    val searchQueryCount: Int = 20,
    val searchDisplayType: CategoryDisplayType = CategoryDisplayType.Grid,
    val searchFilters: MediaFilters = MediaFilters(),
    val peopleShowNames: Boolean = true,
    val peopleShowMediaCounts: Boolean = true,
    val peopleShowClans: Boolean = true,
    val peopleFilters: MediaFilters = MediaFilters(),
    val peopleFeedFilters: MediaFilters = MediaFilters(),
    val peopleFeedShuffled: Boolean = false,
    // what a category says about itself when a person's, a clan's or a place's categories are being
    // listed.  kept per area, because the two are read differently - see CategoryLabels
    val peopleShowCategoryYear: Boolean = true,
    val peopleShowCategoryTitle: Boolean = true,
    val placeShowCategoryYear: Boolean = true,
    val placeShowCategoryTitle: Boolean = true,
    val placeFeedFilters: MediaFilters = MediaFilters(),
    val placeFeedShuffled: Boolean = false,
    // stored with the media preferences rather than the people ones - it applies wherever media is
    // shown - but offered beside the rest of the face settings, since it is face data it draws
    val mediaShowFaceHighlights: Boolean = false,
    val isDeveloperMode: Boolean = false,
    val developerLogs: List<DeveloperLog> = emptyList(),
    val faceRecognitionAccess: ScopeAccess = ScopeAccess.Unknown,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val authService: AuthService,
        private val categoryPreferenceRepository: CategoryPreferenceRepository,
        private val notificationPreferenceRepository: NotificationPreferenceRepository,
        private val mediaPreferenceRepository: MediaPreferenceRepository,
        private val peoplePreferenceRepository: PeoplePreferenceRepository,
        private val placePreferenceRepository: PlacePreferenceRepository,
        private val randomPreferenceRepository: RandomPreferenceRepository,
        private val searchPreferenceRepository: SearchPreferenceRepository,
        private val widgetRandomPhotoService: us.mikeandwan.photos.domain.services.WidgetRandomPhotoService,
        private val fileStorageRepository: FileStorageRepository,
        private val errorRepository: ErrorRepository,
    ) : ViewModel() {
        val uiState =
            combine(
                notificationPreferenceRepository.getDoNotify(),
                notificationPreferenceRepository.getDoVibrate(),
                categoryPreferenceRepository.getCategoryPreference(),
                mediaPreferenceRepository.getSlideshowIntervalSeconds(),
                mediaPreferenceRepository.getMediaPreference(),
                randomPreferenceRepository.getSlideshowIntervalSeconds(),
                randomPreferenceRepository.getRandomPreferences(),
                searchPreferenceRepository.getSearchesToSaveCount(),
                searchPreferenceRepository.getSearchPreference(),
                errorRepository.isDeveloperMode,
                errorRepository.developerLogs,
                authService.faceRecognitionAccess,
                peoplePreferenceRepository.getPeoplePreference(),
                placePreferenceRepository.getPlacePreference(),
            ) { args: Array<Any?> ->
                @Suppress("UNCHECKED_CAST")
                val developerLogs = args[10] as List<DeveloperLog>
                val categoryPreference = args[2] as CategoryPreference
                val searchPreference = args[8] as SearchPreference
                val mediaPreference = args[4] as us.mikeandwan.photos.domain.models.MediaPreference
                val randomPreference = args[6] as us.mikeandwan.photos.domain.models.RandomPreference
                val peoplePreference = args[12] as PeoplePreference
                val placePreference = args[13] as PlacePreference

                SettingsUiState(
                    notificationDoNotify = args[0] as Boolean,
                    notificationDoVibrate = args[1] as Boolean,
                    categoryDisplayType = categoryPreference.displayType,
                    categoryFilters = categoryPreference.filters,
                    mediaFilters = mediaPreference.filters,
                    photoSlideshowInterval = args[3] as Int,
                    randomSlideshowInterval = args[5] as Int,
                    randomShowWidgetInfo = randomPreference.showWidgetInfo,
                    searchQueryCount = args[7] as Int,
                    searchDisplayType = searchPreference.displayType,
                    searchFilters = searchPreference.filters,
                    peopleShowNames = peoplePreference.showNames,
                    peopleShowMediaCounts = peoplePreference.showMediaCounts,
                    peopleShowClans = peoplePreference.showClans,
                    peopleFilters = peoplePreference.filters,
                    peopleFeedFilters = peoplePreference.feedFilters,
                    peopleFeedShuffled = peoplePreference.feedShuffled,
                    peopleShowCategoryYear = peoplePreference.showCategoryYear,
                    peopleShowCategoryTitle = peoplePreference.showCategoryTitle,
                    placeShowCategoryYear = placePreference.showCategoryYear,
                    placeShowCategoryTitle = placePreference.showCategoryTitle,
                    placeFeedFilters = placePreference.feedFilters,
                    placeFeedShuffled = placePreference.feedShuffled,
                    mediaShowFaceHighlights = mediaPreference.showFaceHighlights,
                    isDeveloperMode = args[9] as Boolean,
                    developerLogs = developerLogs,
                    faceRecognitionAccess = args[11] as ScopeAccess,
                )
            }.stateIn(viewModelScope, WhileSubscribed(5000), SettingsUiState())

        /**
         * Applies a change from the settings screen.  The few that need the activity - the
         * notification permission, the widget, signing in and out - are the route's to handle, and
         * are ignored here.
         */
        fun onAction(action: SettingsAction) {
            when (action) {
                is SettingsAction.SetNotificationDoVibrate -> setNotificationDoVibrate(action.value)

                is SettingsAction.SetCategoryDisplayType -> setCategoryDisplayType(action.value)

                is SettingsAction.SetPhotoSlideshowInterval -> setPhotoSlideshowInterval(action.value)

                is SettingsAction.SetRandomSlideshowInterval -> setRandomSlideshowInterval(action.value)

                is SettingsAction.SetSearchQueryCount -> setSearchQueryCount(action.value)

                is SettingsAction.SetSearchDisplayType -> setSearchDisplayType(action.value)

                is SettingsAction.SetPeopleShowNames -> setPeopleShowNames(action.value)

                is SettingsAction.SetPeopleShowMediaCounts -> setPeopleShowMediaCounts(action.value)

                is SettingsAction.SetPeopleShowClans -> setPeopleShowClans(action.value)

                is SettingsAction.SetPeopleShowCategoryYear -> setPeopleShowCategoryYear(action.value)

                is SettingsAction.SetPeopleShowCategoryTitle -> setPeopleShowCategoryTitle(action.value)

                is SettingsAction.SetPlaceShowCategoryYear -> setPlaceShowCategoryYear(action.value)

                is SettingsAction.SetPlaceShowCategoryTitle -> setPlaceShowCategoryTitle(action.value)

                is SettingsAction.SetMediaShowFaceHighlights -> setMediaShowFaceHighlights(action.value)

                is SettingsAction.SetCategoryFilters -> setCategoryFilters(action.filters)

                is SettingsAction.SetMediaFilters -> setMediaFilters(action.filters)

                is SettingsAction.SetSearchFilters -> setSearchFilters(action.filters)

                is SettingsAction.SetPeopleFilters -> setPeopleFilters(action.filters)

                is SettingsAction.SetPeopleFeedFilters -> setPeopleFeedFilters(action.filters)

                is SettingsAction.SetPlaceFeedFilters -> setPlaceFeedFilters(action.filters)

                is SettingsAction.SetPeopleFeedShuffled -> setPeopleFeedShuffled(action.value)

                is SettingsAction.SetPlaceFeedShuffled -> setPlaceFeedShuffled(action.value)

                is SettingsAction.ToggleDeveloperMode -> toggleDeveloperMode(action.code)

                is SettingsAction.ClearLogs -> clearLogs()

                is SettingsAction.ClearCache -> clearCache()

                is SettingsAction.SetNotificationDoNotify,
                is SettingsAction.SetRandomShowWidgetInfo,
                SettingsAction.Logout,
                SettingsAction.Reauthorize,
                -> Unit
            }
        }

        fun setNotificationDoNotify(doNotify: Boolean) {
            viewModelScope.launch {
                notificationPreferenceRepository.setDoNotify(doNotify)
            }
        }

        private fun setNotificationDoVibrate(doVibrate: Boolean) {
            viewModelScope.launch {
                notificationPreferenceRepository.setDoVibrate(doVibrate)
            }
        }

        private fun setCategoryDisplayType(categoryDisplayType: CategoryDisplayType) {
            viewModelScope.launch {
                categoryPreferenceRepository.setCategoryDisplayType(categoryDisplayType)
            }
        }

        private fun setPhotoSlideshowInterval(slideshowInterval: Int) {
            viewModelScope.launch {
                mediaPreferenceRepository.setSlideshowIntervalSeconds(slideshowInterval)
            }
        }

        private fun setRandomSlideshowInterval(slideshowInterval: Int) {
            viewModelScope.launch {
                randomPreferenceRepository.setSlideshowIntervalSeconds(slideshowInterval)
            }
        }

        fun setRandomShowWidgetInfo(
            show: Boolean,
            context: Context,
        ) {
            viewModelScope.launch {
                randomPreferenceRepository.setShowWidgetInfo(show)
                widgetRandomPhotoService.updateShowInfo(context, show)
            }
        }

        private fun setSearchQueryCount(searchQueryCount: Int) {
            viewModelScope.launch {
                searchPreferenceRepository.setSearchesToSaveCount(searchQueryCount)
            }
        }

        private fun setSearchDisplayType(searchDisplayType: CategoryDisplayType) {
            viewModelScope.launch {
                searchPreferenceRepository.setSearchDisplayType(searchDisplayType)
            }
        }

        private fun toggleDeveloperMode(code: String) {
            if (errorRepository.toggleDeveloperMode(code)) {
                val msg = if (errorRepository.isDeveloperMode.value) {
                    "Developer mode enabled"
                } else {
                    "Developer mode disabled"
                }

                errorRepository.showError(msg)
            } else {
                errorRepository.showError("Invalid developer code")
            }
        }

        private fun clearLogs() {
            viewModelScope.launch {
                errorRepository.clearLogs()
            }
        }

        private fun clearCache() {
            viewModelScope.launch {
                fileStorageRepository.clearImageCache()
                errorRepository.showError("Cache cleared")
            }
        }

        private fun setPeopleShowNames(show: Boolean) {
            viewModelScope.launch {
                peoplePreferenceRepository.setShowNames(show)
            }
        }

        private fun setPeopleShowMediaCounts(show: Boolean) {
            viewModelScope.launch {
                peoplePreferenceRepository.setShowMediaCounts(show)
            }
        }

        private fun setPeopleShowCategoryYear(show: Boolean) {
            viewModelScope.launch {
                peoplePreferenceRepository.setShowCategoryYear(show)
            }
        }

        private fun setPeopleShowCategoryTitle(show: Boolean) {
            viewModelScope.launch {
                peoplePreferenceRepository.setShowCategoryTitle(show)
            }
        }

        private fun setPlaceShowCategoryYear(show: Boolean) {
            viewModelScope.launch {
                placePreferenceRepository.setShowCategoryYear(show)
            }
        }

        private fun setPlaceShowCategoryTitle(show: Boolean) {
            viewModelScope.launch {
                placePreferenceRepository.setShowCategoryTitle(show)
            }
        }

        private fun setPeopleShowClans(show: Boolean) {
            viewModelScope.launch {
                peoplePreferenceRepository.setShowClans(show)
            }
        }

        private fun setCategoryFilters(filters: MediaFilters) {
            viewModelScope.launch {
                categoryPreferenceRepository.setFilters(filters)
            }
        }

        private fun setMediaFilters(filters: MediaFilters) {
            viewModelScope.launch {
                mediaPreferenceRepository.setFilters(filters)
            }
        }

        private fun setSearchFilters(filters: MediaFilters) {
            viewModelScope.launch {
                searchPreferenceRepository.setFilters(filters)
            }
        }

        private fun setPeopleFilters(filters: MediaFilters) {
            viewModelScope.launch {
                peoplePreferenceRepository.setFilters(filters)
            }
        }

        private fun setPeopleFeedShuffled(shuffled: Boolean) {
            viewModelScope.launch {
                peoplePreferenceRepository.setFeedShuffled(shuffled)
            }
        }

        private fun setPlaceFeedShuffled(shuffled: Boolean) {
            viewModelScope.launch {
                placePreferenceRepository.setFeedShuffled(shuffled)
            }
        }

        private fun setPeopleFeedFilters(filters: MediaFilters) {
            viewModelScope.launch {
                peoplePreferenceRepository.setFeedFilters(filters)
            }
        }

        private fun setPlaceFeedFilters(filters: MediaFilters) {
            viewModelScope.launch {
                placePreferenceRepository.setFeedFilters(filters)
            }
        }

        private fun setMediaShowFaceHighlights(show: Boolean) {
            viewModelScope.launch {
                mediaPreferenceRepository.setShowFaceHighlights(show)
            }
        }

        fun logout(context: Context) {
            viewModelScope.launch {
                authService.logout(context)
            }
        }

        // a fresh login is the only thing that can widen a grant, so an authorization the current
        // credentials do not carry is offered as signing in again rather than as a retry
        fun reauthorize(context: Context) {
            viewModelScope.launch {
                authService.login(context)
            }
        }
    }
