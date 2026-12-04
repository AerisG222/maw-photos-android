package us.mikeandwan.photos.data.repository

import androidx.room.withTransaction
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import us.mikeandwan.photos.data.api.ApiResult
import us.mikeandwan.photos.data.api.CategoryApiClient
import us.mikeandwan.photos.data.database.CategoryDao
import us.mikeandwan.photos.data.database.MawDatabase
import us.mikeandwan.photos.data.database.ScaleDao
import us.mikeandwan.photos.data.database.Year
import us.mikeandwan.photos.data.database.YearDao
import us.mikeandwan.photos.di.ApplicationScope
import us.mikeandwan.photos.domain.models.Category
import us.mikeandwan.photos.domain.models.ExternalCallStatus
import us.mikeandwan.photos.domain.models.Media
import us.mikeandwan.photos.data.api.Category as ApiCategory
import us.mikeandwan.photos.data.database.Category as DbCategory

@Singleton
class CategoryRepository
    @Inject
    constructor(
        private val api: CategoryApiClient,
        private val db: MawDatabase,
        private val yearDao: YearDao,
        private val catDao: CategoryDao,
        private val scaleDao: ScaleDao,
        private val apiErrorHandler: ApiErrorHandler,
        // loads started here are for the app rather than for the screen that asked, so they finish
        // even when that screen has gone
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        companion object {
            private const val ERR_MSG_LOAD_YEARS =
                "Unable to load years at this time.  Please try again later."
            private const val ERR_MSG_LOAD_CATEGORIES =
                "Unable to load categories at this time.  Please try again later."
            private const val ERR_MSG_LOAD_MEDIA =
                "Unable to load media for the category at this time.  Please try again later."
            private const val ERR_MSG_SET_FAVORITE =
                "Unable to update the favorite at this time.  Please try again later."

            private const val MEDIA_CACHE_SIZE = 8
        }

        // the media of the categories looked at most recently, least recent first.  held as state
        // rather than handed out per call so every screen over a category - the grid and the pager
        // above it - reads the same list, and a favorite toggled in one is already true in the other.
        private val categoryMedia = MutableStateFlow<Map<Uuid, List<Media>>>(emptyMap())

        private var backfill: Job? = null

        /**
         * Loads the categories of every year that has not had them yet, one at a time and paced so
         * as not to hammer the api, and carries on as new years turn up.
         *
         * Started explicitly once the user is signed in, rather than as a side effect of this being
         * created: before that every call it made would only fail.  Starting it again does nothing.
         */
        fun startBackfillingYears() {
            if (backfill?.isActive == true) {
                return
            }

            backfill = scope.launch {
                yearDao
                    .getYearsNeedingInitialization()
                    .collectLatest { years ->
                        try {
                            years.forEach { year ->
                                delay(200.milliseconds)

                                if (loadCategories(year) is ExternalCallStatus.Success) {
                                    yearDao.upsert(listOf(Year(year, true)))
                                }
                            }
                        } catch (e: CancellationException) {
                            // list changed which could be expected based on updating the year a few lines above, swallow
                        }
                    }
            }
        }

        fun getYears() = yearDao.getYears().distinctUntilChanged()

        fun getMostRecentYear() = yearDao.getMostRecentYear().distinctUntilChanged()

        fun getCategories(year: Int) =
            catDao
                .getCategoriesForYear(year)
                .map { dbList -> dbList.map { dbCat -> dbCat.toDomainCategory() } }
                .distinctUntilChanged()

        fun getCategory(categoryId: Uuid) =
            catDao
                .getCategory(categoryId)
                .map { dbCat -> dbCat?.toDomainCategory() }
                .distinctUntilChanged()

        /**
         * A category's media, once [loadMedia] has fetched it - nothing until then, rather than an
         * empty list that would look like a category with nothing in it.
         */
        fun getMedia(categoryId: Uuid): Flow<List<Media>> =
            categoryMedia
                .map { it[categoryId] }
                .filterNotNull()
                .distinctUntilChanged()

        /** Fetches the years when none have been yet. */
        suspend fun ensureYears() {
            if (getYears().first().isEmpty()) {
                loadYears(ERR_MSG_LOAD_YEARS)
            }
        }

        /**
         * Fetches a year's categories when there are none yet, or when what is saved predates the
         * media types being recorded - the first is waited for, the second is not, since there is
         * already something to show.
         */
        suspend fun ensureCategories(year: Int) {
            val saved = getCategories(year).first()

            if (saved.isEmpty()) {
                loadCategories(year)
            } else if (saved.any { it.mediaTypes.isEmpty() }) {
                scope.launch { loadCategories(year) }
            }
        }

        /** The same as [ensureCategories], for one category. */
        suspend fun ensureCategory(categoryId: Uuid) {
            val saved = getCategory(categoryId).first()

            if (saved == null) {
                loadCategory(categoryId)
            } else if (saved.mediaTypes.isEmpty()) {
                scope.launch { loadCategory(categoryId) }
            }
        }

        /** Asks for whatever has changed since the newest category saved, and saves it. */
        suspend fun loadUpdatedCategories(): ExternalCallStatus<List<Category>> {
            val modifyDate = catDao
                .getMostRecentModifiedDate()
                .firstOrNull()
                ?: return ExternalCallStatus.Success(emptyList())

            return apiErrorHandler.toCallStatus(
                api.getUpdatedCategories(modifyDate),
                ERR_MSG_LOAD_CATEGORIES,
            ) { categories ->
                if (categories.isNotEmpty()) {
                    val allYears = yearDao.getYears().first()
                    val newYears = categories
                        .map { it.effectiveDate.year }
                        .distinct()
                        .filter { !allYears.contains(it) }
                        .map { Year(it, false) }

                    saveCategoriesToDb(categories, newYears)
                }

                categories.map { it.toDomainCategory() }
            }
        }

        /**
         * Fetches a category's media into what [getMedia] reads, unless it is already held - the
         * media in a category does not change under the person looking at it, except by what they
         * do to it here.
         */
        suspend fun loadMedia(categoryId: Uuid): ExternalCallStatus<List<Media>> {
            categoryMedia.value[categoryId]?.let { held ->
                putMedia(categoryId, held)

                return ExternalCallStatus.Success(held)
            }

            return apiErrorHandler.toCallStatus(
                api.getMediaForCategory(categoryId),
                ERR_MSG_LOAD_MEDIA,
            ) { result ->
                val media = result.mapNotNull { it.toDomainMedia() }

                if (media.isNotEmpty()) {
                    putMedia(categoryId, media)
                }

                media
            }
        }

        suspend fun setFavorite(
            categoryId: Uuid,
            isFavorite: Boolean,
        ): ExternalCallStatus<Category> =
            apiErrorHandler.toCallStatus(
                api.setFavorite(categoryId, isFavorite),
                ERR_MSG_SET_FAVORITE,
            ) { category ->
                catDao.setIsFavorite(category.id, category.isFavorite)

                category.toDomainCategory()
            }

        suspend fun loadYears(errorMessage: String?): ExternalCallStatus<List<Int>> =
            apiErrorHandler.toCallStatus(api.getYears(), errorMessage) { years ->
                if (years.isNotEmpty()) {
                    db.withTransaction {
                        yearDao.upsert(years.map { Year(it) })
                    }
                }

                years
            }

        suspend fun loadCategories(year: Int): ExternalCallStatus<List<ApiCategory>> =
            apiErrorHandler.toCallStatus(
                api.getCategoriesForYear(year),
                ERR_MSG_LOAD_CATEGORIES,
            ) { categories ->
                saveCategoriesToDb(categories, listOf(Year(year, true)))

                categories
            }

        suspend fun loadCategory(categoryId: Uuid): ExternalCallStatus<ApiCategory> =
            when (val result = api.getCategory(categoryId)) {
                is ApiResult.Error -> {
                    apiErrorHandler.handleError(result, ERR_MSG_LOAD_CATEGORIES)
                }

                is ApiResult.Empty -> {
                    apiErrorHandler.handleEmpty(result, ERR_MSG_LOAD_CATEGORIES)
                }

                is ApiResult.Success -> {
                    val category = result.result

                    if (category == null) {
                        ExternalCallStatus.Error("Category not found")
                    } else {
                        saveCategoriesToDb(listOf(category))
                        ExternalCallStatus.Success(category)
                    }
                }
            }

        private suspend fun saveCategoriesToDb(
            apiCategories: List<ApiCategory>,
            yearsToUpsert: List<Year> = emptyList(),
        ) {
            if (apiCategories.isEmpty()) return

            val dbCategories = apiCategories.map { it.toDatabaseCategory() }
            val dbMediaFiles = prepareMediaFilesForDatabase(apiCategories)

            db.withTransaction {
                catDao.upsertCategories(dbCategories)
                catDao.upsertMediaFiles(dbMediaFiles)
                if (yearsToUpsert.isNotEmpty()) {
                    yearDao.upsert(yearsToUpsert)
                }
            }
        }

        /** Replaces one media item wherever its category's media is held, toggling a favorite say. */
        fun updateMedia(updated: Media) {
            categoryMedia.update { held ->
                val list = held[updated.categoryId] ?: return@update held
                val index = list.indexOfFirst { it.id == updated.id }

                if (index < 0) {
                    held
                } else {
                    held + (updated.categoryId to list.toMutableList().also { it[index] = updated })
                }
            }
        }

        // most recent last, so the one to drop when there are too many is always the first
        private fun putMedia(
            categoryId: Uuid,
            media: List<Media>,
        ) {
            categoryMedia.update { held ->
                val next = LinkedHashMap(held)

                next.remove(categoryId)
                next[categoryId] = media

                while (next.size > MEDIA_CACHE_SIZE) {
                    next.remove(next.keys.first())
                }

                next
            }
        }

        private fun ApiCategory.toDatabaseCategory(): DbCategory =
            DbCategory(
                this.id,
                this.effectiveDate.year,
                this.name,
                this.effectiveDate,
                this.modified,
                this.isFavorite,
                this.mediaTypes,
            )

        suspend fun prepareMediaFilesForDatabase(
            categories: List<ApiCategory>,
        ): List<us.mikeandwan.photos.data.database.MediaFile> {
            val scales = scaleDao
                .getScales()
                .first()
                .associateBy { it.code }

            return categories.flatMap { category ->
                category.teaser.files.map { file ->
                    val scale = scales[file.scale]
                        ?: throw IllegalArgumentException("Scale ${file.scale} not found in database")

                    us.mikeandwan.photos.data.database.MediaFile(
                        category.id,
                        scale.id,
                        file.type,
                        file.path,
                    )
                }
            }
        }
    }
