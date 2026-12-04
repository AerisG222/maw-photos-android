package us.mikeandwan.photos.data.api

import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.datetime.LocalDate
import kotlinx.datetime.serializers.LocalDateIso8601Serializer
import kotlinx.serialization.Serializable
import us.mikeandwan.photos.data.api.serializers.InstantSerializer

@Serializable
data class Category(
    val id: Uuid,
    val name: String,
    @Serializable(with = LocalDateIso8601Serializer::class)
    val effectiveDate: LocalDate,
    @Serializable(with = InstantSerializer::class)
    val modified: Instant,
    val isFavorite: Boolean,
    val teaser: Media,
    val mediaTypes: List<String>,
    // how many of the caller's media in this category a person or clan appears in.  only the
    // person and clan category listings populate it; everywhere else the category is the whole of
    // what is being listed, and the API leaves it out.
    val mediaCount: Int? = null,
)
