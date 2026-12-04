package us.mikeandwan.photos.data.repository

import kotlin.uuid.Uuid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import us.mikeandwan.photos.domain.models.MediaFileType
import us.mikeandwan.photos.domain.models.MediaType
import us.mikeandwan.photos.data.api.Media as ApiMedia
import us.mikeandwan.photos.data.api.MediaFile as ApiMediaFile

class ExtensionsTest {
    @Test
    fun `maps the media types this build knows`() {
        val media = apiMedia(type = "video", files = listOf(apiFile("video"), apiFile("video-poster")))
            .toDomainMedia()

        assertEquals(MediaType.Video, media?.type)
        assertEquals(listOf(MediaFileType.Video, MediaFileType.VideoPoster), media?.files?.map { it.type })
    }

    @Test
    fun `leaves out media of a type the server added after this build`() {
        assertNull(apiMedia(type = "hologram").toDomainMedia())
    }

    @Test
    fun `keeps the media but drops a file of an unknown type`() {
        val media = apiMedia(type = "photo", files = listOf(apiFile("photo"), apiFile("depth-map")))
            .toDomainMedia()

        assertEquals(listOf(MediaFileType.Photo), media?.files?.map { it.type })
    }

    private fun apiMedia(
        type: String,
        files: List<ApiMediaFile> = emptyList(),
    ) = ApiMedia(
        id = Uuid.random(),
        categoryId = Uuid.random(),
        type = type,
        isFavorite = false,
        files = files,
    )

    private fun apiFile(type: String) =
        ApiMediaFile(
            id = Uuid.random(),
            scale = "qvg-fill",
            type = type,
            path = "https://example.invalid/$type",
        )
}
