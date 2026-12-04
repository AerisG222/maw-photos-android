package us.mikeandwan.photos.data.api

import kotlin.time.Instant
import kotlin.uuid.Uuid
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

internal interface CategoryApi {
    @GET("categories/years")
    suspend fun getYears(): Response<List<Int>>

    @GET("categories/years/{year}")
    suspend fun getCategoriesForYear(
        @Path("year") year: Int,
    ): Response<List<Category>>

    @GET("categories/{categoryId}")
    suspend fun getCategory(
        @Path("categoryId") categoryId: Uuid,
    ): Response<Category?>

    @PUT("categories/{categoryId}/favorite")
    suspend fun setFavorite(
        @Path("categoryId") categoryId: Uuid,
        @Body favoriteRequest: FavoriteRequest,
    ): Response<Category>

    @GET("categories/{categoryId}/media")
    suspend fun getMediaForCategory(
        @Path("categoryId") categoryId: Uuid,
    ): Response<List<Media>>

    @GET("categories/search")
    suspend fun search(
        @Query("s") query: String,
        @Query("o") start: Int,
        @Query("f") favoritesOnly: Boolean?,
        @Query("t") mediaType: String?,
    ): Response<SearchResults<Category>>

    @GET("categories/updates/{date}")
    suspend fun getUpdatedCategories(
        @Path("date") date: Instant,
    ): Response<List<Category>>
}
