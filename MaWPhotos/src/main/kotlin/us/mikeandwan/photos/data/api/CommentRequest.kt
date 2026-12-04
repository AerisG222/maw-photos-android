package us.mikeandwan.photos.data.api

import kotlinx.serialization.Serializable

@Serializable
data class CommentRequest(
    val body: String,
)
