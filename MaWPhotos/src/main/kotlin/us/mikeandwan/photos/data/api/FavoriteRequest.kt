package us.mikeandwan.photos.data.api

import kotlinx.serialization.Serializable

@Serializable
data class FavoriteRequest(
    val isFavorite: Boolean,
)
