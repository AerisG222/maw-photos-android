package us.mikeandwan.photos.ui.components.mediapager

import kotlin.uuid.Uuid
import kotlinx.serialization.json.JsonElement
import us.mikeandwan.photos.domain.models.Category
import us.mikeandwan.photos.domain.models.Comment
import us.mikeandwan.photos.domain.models.FaceHighlight
import us.mikeandwan.photos.domain.models.Media
import us.mikeandwan.photos.domain.models.MediaFaces
import us.mikeandwan.photos.domain.models.Place
import us.mikeandwan.photos.domain.services.MediaListState

/**
 * What [MediaPagerScreen] draws, whichever list it was opened over - a category, a media feed or the
 * random photos.
 */
data class MediaPagerUiState(
    // the category the active media belongs to.  in a media feed or the random photos this changes
    // as the pager moves rather than being fixed for the screen
    val category: Category? = null,
    val media: List<Media> = emptyList(),
    val activeId: Uuid = Uuid.NIL,
    // where [activeId] sits in [media], or -1 while it is not there
    val activeIndex: Int = -1,
    val activeMedia: Media? = null,
    val isSlideshowPlaying: Boolean = false,
    val showDetailSheet: Boolean = false,
    val exif: JsonElement? = null,
    val comments: List<Comment> = emptyList(),
    // the boxes drawn over the photo - empty whenever highlighting is off
    val faces: List<FaceHighlight> = emptyList(),
    // everyone the pipeline found here, which is not the same as the boxes above: the details
    // sheet names them whether or not the overlay is drawing anything
    val mediaFaces: MediaFaces? = null,
    val places: List<Place>? = null,
    val showFaceHighlights: Boolean = false,
    val canHighlightFaces: Boolean = false,
    val isLoading: Boolean = true,
)

// the active item is looked up once here rather than by each reader of the state, every one of
// which would otherwise scan the list again
fun MediaListState.toMediaPagerUiState(): MediaPagerUiState {
    val activeIndex = media.indexOfFirst { it.id == activeId }
    val activeMedia = media.getOrNull(activeIndex)

    return MediaPagerUiState(
        category = category,
        media = media,
        activeId = activeId,
        activeIndex = activeIndex,
        activeMedia = activeMedia,
        isSlideshowPlaying = isSlideshowPlaying,
        showDetailSheet = showDetailSheet,
        exif = exif,
        comments = comments,
        faces = facesToHighlight,
        mediaFaces = mediaFaces,
        places = places,
        showFaceHighlights = showFaceHighlights,
        canHighlightFaces = canHighlightFaces,
        isLoading = media.isEmpty() || activeMedia == null,
    )
}
