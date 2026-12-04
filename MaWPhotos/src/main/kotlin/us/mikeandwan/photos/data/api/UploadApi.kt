package us.mikeandwan.photos.data.api

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

internal interface UploadApi {
    @Multipart
    @POST("upload/")
    suspend fun uploadFile(
        @Part file: MultipartBody.Part,
    ): Response<UploadedFile>
}
