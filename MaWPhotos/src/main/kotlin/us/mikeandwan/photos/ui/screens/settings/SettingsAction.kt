package us.mikeandwan.photos.ui.screens.settings

import us.mikeandwan.photos.domain.models.CategoryDisplayType
import us.mikeandwan.photos.domain.models.MediaFilters

/**
 * Everything the settings screen can ask for, through the one callback rather than a parameter per
 * preference.
 */
sealed interface SettingsAction {
    data class SetNotificationDoNotify(
        val value: Boolean,
    ) : SettingsAction

    data class SetNotificationDoVibrate(
        val value: Boolean,
    ) : SettingsAction

    data class SetCategoryDisplayType(
        val value: CategoryDisplayType,
    ) : SettingsAction

    data class SetPhotoSlideshowInterval(
        val value: Int,
    ) : SettingsAction

    data class SetRandomSlideshowInterval(
        val value: Int,
    ) : SettingsAction

    data class SetRandomShowWidgetInfo(
        val value: Boolean,
    ) : SettingsAction

    data class SetSearchQueryCount(
        val value: Int,
    ) : SettingsAction

    data class SetSearchDisplayType(
        val value: CategoryDisplayType,
    ) : SettingsAction

    data class SetPeopleShowNames(
        val value: Boolean,
    ) : SettingsAction

    data class SetPeopleShowMediaCounts(
        val value: Boolean,
    ) : SettingsAction

    data class SetPeopleShowClans(
        val value: Boolean,
    ) : SettingsAction

    data class SetPeopleShowCategoryYear(
        val value: Boolean,
    ) : SettingsAction

    data class SetPeopleShowCategoryTitle(
        val value: Boolean,
    ) : SettingsAction

    data class SetPlaceShowCategoryYear(
        val value: Boolean,
    ) : SettingsAction

    data class SetPlaceShowCategoryTitle(
        val value: Boolean,
    ) : SettingsAction

    data class SetMediaShowFaceHighlights(
        val value: Boolean,
    ) : SettingsAction

    data class SetCategoryFilters(
        val filters: MediaFilters,
    ) : SettingsAction

    data class SetMediaFilters(
        val filters: MediaFilters,
    ) : SettingsAction

    data class SetSearchFilters(
        val filters: MediaFilters,
    ) : SettingsAction

    data class SetPeopleFilters(
        val filters: MediaFilters,
    ) : SettingsAction

    data class SetPeopleFeedFilters(
        val filters: MediaFilters,
    ) : SettingsAction

    data class SetPlaceFeedFilters(
        val filters: MediaFilters,
    ) : SettingsAction

    data class SetPeopleFeedShuffled(
        val value: Boolean,
    ) : SettingsAction

    data class SetPlaceFeedShuffled(
        val value: Boolean,
    ) : SettingsAction

    data class ToggleDeveloperMode(
        val code: String,
    ) : SettingsAction

    data object ClearLogs : SettingsAction

    data object ClearCache : SettingsAction

    data object Logout : SettingsAction

    data object Reauthorize : SettingsAction
}
