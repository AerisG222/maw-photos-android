package us.mikeandwan.photos.data.api

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Instant
import kotlin.uuid.Uuid
import retrofit2.Retrofit

@Singleton
class CategoryApiClient
    @Inject
    constructor(
        retrofit: Retrofit,
    ) : BaseApiClient() {
        private val _categoryApi: CategoryApi by lazy { retrofit.create(CategoryApi::class.java) }

        suspend fun getYears(): ApiResult<List<Int>> =
            makeApiCall(
                ::getYears.name,
                suspend {
                    _categoryApi.getYears()
                },
            )

        suspend fun getCategoriesForYear(year: Int): ApiResult<List<Category>> =
            makeApiCall(
                ::getCategoriesForYear.name,
                suspend {
                    _categoryApi.getCategoriesForYear(year)
                },
            )

        suspend fun getCategory(categoryId: Uuid): ApiResult<Category?> =
            makeApiCall(
                ::getCategory.name,
                suspend {
                    _categoryApi.getCategory(categoryId)
                },
            )

        suspend fun setFavorite(
            categoryId: Uuid,
            isFavorite: Boolean,
        ): ApiResult<Category> {
            val req = FavoriteRequest(isFavorite)

            return makeApiCall(
                ::setFavorite.name,
                suspend {
                    _categoryApi.setFavorite(categoryId, req)
                },
            )
        }

        suspend fun getMediaForCategory(categoryId: Uuid): ApiResult<List<Media>> =
            makeApiCall(
                ::getMediaForCategory.name,
                suspend {
                    _categoryApi.getMediaForCategory(categoryId)
                },
            )

        suspend fun search(
            query: String,
            start: Int = 0,
            favoritesOnly: Boolean = false,
            mediaType: String? = null,
        ): ApiResult<SearchResults<Category>> =
            makeApiCall(
                ::search.name,
                suspend {
                    _categoryApi.search(query, start, favoritesOnly.takeIf { it }, mediaType)
                },
            )

        suspend fun getUpdatedCategories(date: Instant): ApiResult<List<Category>> =
            makeApiCall(
                ::getUpdatedCategories.name,
                suspend {
                    _categoryApi.getUpdatedCategories(date)
                },
            )
    }
