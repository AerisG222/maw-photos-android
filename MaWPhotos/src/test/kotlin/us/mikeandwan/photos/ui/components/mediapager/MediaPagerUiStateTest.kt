package us.mikeandwan.photos.ui.components.mediapager

import kotlin.uuid.Uuid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import us.mikeandwan.photos.domain.models.FaceHighlight
import us.mikeandwan.photos.domain.models.Media
import us.mikeandwan.photos.domain.models.MediaFaces
import us.mikeandwan.photos.domain.models.MediaType
import us.mikeandwan.photos.domain.services.MediaListState

class MediaPagerUiStateTest {
    private val media = List(3) { Media(Uuid.random(), Uuid.random(), MediaType.Photo, isFavorite = false) }

    @Test
    fun `the active item is found once and carried with its position`() {
        val state = MediaListState(media = media, activeId = media[2].id).toMediaPagerUiState()

        assertEquals(2, state.activeIndex)
        assertEquals(media[2], state.activeMedia)
        assertFalse(state.isLoading)
    }

    @Test
    fun `it is still loading until the active item is in the list`() {
        val noMedia = MediaListState(activeId = media[0].id).toMediaPagerUiState()
        val notYetListed = MediaListState(media = media, activeId = Uuid.random()).toMediaPagerUiState()
        val nothingActive = MediaListState(media = media).toMediaPagerUiState()

        listOf(noMedia, notYetListed, nothingActive).forEach {
            assertTrue(it.isLoading)
            assertEquals(-1, it.activeIndex)
            assertNull(it.activeMedia)
        }
    }

    @Test
    fun `face boxes are only handed over while highlighting is on and available`() {
        val faces = MediaFaces(highlights = listOf(FaceHighlight(Uuid.random(), null, null, 0f, 0f, 0.5f, 0.5f)))
        val base = MediaListState(media = media, activeId = media[0].id, mediaFaces = faces)

        val on = base.copy(showFaceHighlights = true, canHighlightFaces = true).toMediaPagerUiState()
        val off = base.copy(showFaceHighlights = false, canHighlightFaces = true).toMediaPagerUiState()
        val unavailable = base.copy(showFaceHighlights = true, canHighlightFaces = false).toMediaPagerUiState()

        assertEquals(faces.highlights, on.faces)
        assertTrue(off.faces.isEmpty())
        assertTrue(unavailable.faces.isEmpty())

        // the details sheet reads the faces whether or not any boxes are drawn
        listOf(on, off, unavailable).forEach { assertEquals(faces, it.mediaFaces) }
    }
}
