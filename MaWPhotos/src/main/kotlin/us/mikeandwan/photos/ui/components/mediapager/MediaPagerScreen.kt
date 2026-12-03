package us.mikeandwan.photos.ui.components.mediapager

import androidx.annotation.OptIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import java.io.File
import kotlin.uuid.Uuid
import us.mikeandwan.photos.domain.models.Media
import us.mikeandwan.photos.domain.models.MediaType
import us.mikeandwan.photos.ui.components.loading.Loading
import us.mikeandwan.photos.ui.components.metadata.DetailBottomSheet
import us.mikeandwan.photos.ui.components.metadata.rememberCommentState
import us.mikeandwan.photos.ui.components.metadata.rememberExifState
import us.mikeandwan.photos.ui.components.metadata.rememberWhereState
import us.mikeandwan.photos.ui.components.metadata.rememberWhoState
import us.mikeandwan.photos.ui.components.scaffolds.ItemPagerScaffold
import us.mikeandwan.photos.ui.shared.shareMedia

/**
 * One photo or video at a time, swiped through, with the button bar and the details sheet - the
 * screen behind every pager in the app, whether it was opened over a category, a media feed or the
 * random photos.
 *
 * What differs between them is only where the media comes from, which is the view model's business,
 * and what sits in the top left corner, which is [topLeftContent].
 */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaPagerScreen(
    uiState: MediaPagerUiState,
    videoPlayerDataSourceFactory: HttpDataSource.Factory,
    actions: MediaPagerActions,
    onSelectPerson: (Uuid) -> Unit,
    onSelectPlace: (Uuid) -> Unit,
    modifier: Modifier = Modifier,
    topLeftContent: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    val rotationState = rememberRotation(uiState.activeId)

    // a slideshow left running would go on advancing behind whatever was opened over the pager
    DisposableEffect(actions) {
        onDispose { actions.leave() }
    }

    val exifState = rememberExifState(
        exif = uiState.exif,
        fetchExif = actions::fetchExif,
    )

    val commentState = rememberCommentState(
        comments = uiState.comments,
        fetchComments = actions::fetchComments,
        addComment = actions::addComment,
    )

    val whoState = rememberWhoState(
        faces = uiState.mediaFaces,
        fetchFaces = actions::fetchFaces,
        onSelectPerson = onSelectPerson,
    )

    val whereState = rememberWhereState(
        places = uiState.places,
        fetchPlaces = actions::fetchPlaces,
        onSelectPlace = onSelectPlace,
    )

    if (uiState.isLoading) {
        Loading()
        return
    }

    ItemPagerScaffold(
        showDetails = uiState.showDetailSheet,
        topLeftContent = topLeftContent,
        topRightContent = {
            // counts what has been loaded rather than what the list holds: a paged feed does not
            // say how many there are in total, and a running count is honest about one still paging
            OverlayPositionCount(
                position = uiState.activeIndex + 1,
                count = uiState.media.size,
            )
        },
        bottomBarContent = {
            uiState.activeMedia?.let { activeMedia ->
                ButtonBar(
                    activeMediaType = activeMedia.type,
                    isSlideshowPlaying = uiState.isSlideshowPlaying,
                    isFavorite = activeMedia.isFavorite,
                    showFaceHighlights = uiState.showFaceHighlights,
                    canHighlightFaces = uiState.canHighlightFaces,
                    onRotateLeft = { rotationState.setActiveRotation(-90f) },
                    onRotateRight = { rotationState.setActiveRotation(90f) },
                    onToggleFaceHighlights = actions::toggleFaceHighlights,
                    onToggleFavorite = actions::toggleFavorite,
                    onToggleSlideshow = actions::toggleSlideshow,
                    onShare = { shareMedia(context, actions::saveFileToShare, activeMedia) },
                    onViewDetails = actions::toggleShowDetails,
                )
            }
        },
        detailSheetContent = {
            uiState.activeMedia?.let { activeMedia ->
                DetailBottomSheet(
                    activeMedia = activeMedia,
                    sheetState = sheetState,
                    exifState = exifState,
                    commentState = commentState,
                    whoState = whoState,
                    whereState = whereState,
                    canShowWho = uiState.canHighlightFaces,
                    onDismissRequest = actions::toggleShowDetails,
                )
            }
        },
        modifier = modifier,
    ) {
        MediaPager(
            media = uiState.media,
            activeId = uiState.activeId,
            videoPlayerDataSourceFactory = videoPlayerDataSourceFactory,
            setActiveId = actions::setActiveId,
            activeRotation = rotationState.activeRotation,
            faces = uiState.faces,
            onZoomChanged = actions::setIsZoomed,
        )
    }
}

private object PreviewMediaPagerActions : MediaPagerActions {
    override fun setActiveId(id: Uuid) = Unit

    override fun toggleSlideshow() = Unit

    override fun setIsZoomed(isZoomed: Boolean) = Unit

    override fun toggleShowDetails() = Unit

    override fun toggleFaceHighlights() = Unit

    override fun toggleFavorite() = Unit

    override fun fetchExif() = Unit

    override fun fetchComments() = Unit

    override fun fetchFaces() = Unit

    override fun fetchPlaces() = Unit

    override fun addComment(comment: String) = Unit

    override fun saveFileToShare(
        url: String,
        onComplete: (File) -> Unit,
    ) = Unit

    override fun leave() = Unit
}

@OptIn(UnstableApi::class)
@Preview(showBackground = true)
@Composable
private fun MediaPagerScreenPreview() {
    val media = List(3) { Media(Uuid.random(), Uuid.random(), MediaType.Photo, isFavorite = it == 1) }

    MediaPagerScreen(
        uiState = MediaPagerUiState(
            media = media,
            activeId = media[1].id,
            activeIndex = 1,
            activeMedia = media[1],
            isLoading = false,
        ),
        videoPlayerDataSourceFactory = DefaultHttpDataSource.Factory(),
        actions = PreviewMediaPagerActions,
        onSelectPerson = {},
        onSelectPlace = {},
    )
}

@OptIn(UnstableApi::class)
@Preview(showBackground = true)
@Composable
private fun MediaPagerScreenLoadingPreview() {
    MediaPagerScreen(
        uiState = MediaPagerUiState(),
        videoPlayerDataSourceFactory = DefaultHttpDataSource.Factory(),
        actions = PreviewMediaPagerActions,
        onSelectPerson = {},
        onSelectPlace = {},
    )
}
