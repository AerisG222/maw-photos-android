package us.mikeandwan.photos.data.api

import kotlinx.serialization.Serializable

@Serializable
data class UploadedFile(
    val name: String,
    val size: Long,
)
