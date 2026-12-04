package us.mikeandwan.photos.data.api

import retrofit2.Response
import retrofit2.http.GET

internal interface ConfigApi {
    @GET("auth/account-status")
    suspend fun getAccountStatus(): Response<AccountStatus>

    @GET("config/scales")
    suspend fun getScales(): Response<List<Scale>>
}
