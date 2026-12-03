package us.mikeandwan.photos.ui.components.mediapager

import java.io.File
import kotlin.uuid.Uuid
import us.mikeandwan.photos.domain.services.MediaListAction
import us.mikeandwan.photos.domain.services.MediaListService

/**
 * Everything [MediaPagerScreen] can ask of whatever is behind it.
 *
 * The same for every pager, so each view model takes it by delegation to [MediaListPagerActions]
 * rather than repeating a dozen one-line forwards to the service - and the category and random
 * pagers already extend view models of their own, so it cannot come from a shared base class.
 */
interface MediaPagerActions {
    fun setActiveId(id: Uuid)

    fun toggleSlideshow()

    fun setIsZoomed(isZoomed: Boolean)

    fun toggleShowDetails()

    fun toggleFaceHighlights()

    fun toggleFavorite()

    fun fetchExif()

    fun fetchComments()

    fun fetchFaces()

    fun fetchPlaces()

    fun addComment(comment: String)

    fun saveFileToShare(
        url: String,
        onComplete: (File) -> Unit,
    )

    // the pager has gone off screen, but its view model has not gone with it
    fun leave()
}

class MediaListPagerActions(
    private val mediaListService: MediaListService,
) : MediaPagerActions {
    override fun setActiveId(id: Uuid) = mediaListService.onAction(MediaListAction.SetActiveId(id))

    override fun leave() = mediaListService.onAction(MediaListAction.Leave)

    override fun toggleSlideshow() = mediaListService.onAction(MediaListAction.ToggleSlideshow)

    override fun setIsZoomed(isZoomed: Boolean) = mediaListService.onAction(MediaListAction.SetIsZoomed(isZoomed))

    override fun toggleShowDetails() = mediaListService.onAction(MediaListAction.ToggleShowDetails)

    override fun toggleFaceHighlights() = mediaListService.onAction(MediaListAction.ToggleFaceHighlights)

    // read from the service rather than from a view model's ui state, which stops assembling once
    // the screen stops collecting it
    override fun toggleFavorite() {
        mediaListService.state.value.activeMedia?.let {
            mediaListService.onAction(MediaListAction.SetIsFavorite(!it.isFavorite))
        }
    }

    override fun fetchExif() = mediaListService.onAction(MediaListAction.FetchExif)

    override fun fetchComments() = mediaListService.onAction(MediaListAction.FetchComments)

    override fun fetchFaces() = mediaListService.onAction(MediaListAction.FetchFaces)

    override fun fetchPlaces() = mediaListService.onAction(MediaListAction.FetchPlaces)

    override fun addComment(comment: String) = mediaListService.onAction(MediaListAction.AddComment(comment))

    override fun saveFileToShare(
        url: String,
        onComplete: (File) -> Unit,
    ) = mediaListService.onAction(MediaListAction.SaveFileToShare(url, onComplete))
}
