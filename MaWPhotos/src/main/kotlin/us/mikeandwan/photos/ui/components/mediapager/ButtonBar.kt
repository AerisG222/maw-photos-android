package us.mikeandwan.photos.ui.components.mediapager

import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import us.mikeandwan.photos.R
import us.mikeandwan.photos.domain.models.MediaType
import us.mikeandwan.photos.ui.theme.MawPhotosTheme

/**
 * The actions on the item being looked at, as a floating toolbar over the bottom of the pager - it
 * covers only as much of the photo as the buttons need, where a full-width bar hid a strip of it.
 */
@Composable
fun ButtonBar(
    activeMediaType: MediaType,
    isSlideshowPlaying: Boolean,
    isFavorite: Boolean,
    showFaceHighlights: Boolean,
    // the switch is absent rather than disabled when the API would refuse the calls behind the
    // overlay - the same reason the settings screen leaves those preferences out entirely
    canHighlightFaces: Boolean,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onToggleFaceHighlights: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleSlideshow: () -> Unit,
    onShare: () -> Unit,
    onViewDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalFloatingToolbar(
        expanded = true,
        // the colors the full-width bar had - quiet grey icons, so the one toggle that fills in when
        // on is what stands out
        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
            toolbarContainerColor = MaterialTheme.colorScheme.primaryContainer,
            toolbarContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = modifier,
    ) {
        // the toolbar sets the content color for its container, and the toggles whose icon already
        // changes with their state keep to it rather than also changing color
        val iconColor = LocalContentColor.current
        val iconSwapToggleColors = IconButtonDefaults.iconToggleButtonColors(
            contentColor = iconColor,
            checkedContentColor = iconColor,
        )

        if (activeMediaType == MediaType.Photo) {
            IconButton(onClick = onRotateLeft) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_rotate_left),
                    contentDescription = stringResource(id = R.string.rotate_left_icon_description),
                )
            }

            IconButton(onClick = onRotateRight) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_rotate_right),
                    contentDescription = stringResource(id = R.string.rotate_right_icon_description),
                )
            }

            if (canHighlightFaces) {
                // the same icon either way, so being on is shown by filling it in
                IconToggleButton(
                    checked = showFaceHighlights,
                    onCheckedChange = { onToggleFaceHighlights() },
                    colors = IconButtonDefaults.iconToggleButtonColors(
                        contentColor = iconColor,
                        checkedContainerColor = MaterialTheme.colorScheme.primary,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_face),
                        contentDescription = stringResource(
                            id = R.string.toggle_face_highlights_icon_description,
                        ),
                    )
                }
            }

            IconToggleButton(
                checked = isSlideshowPlaying,
                onCheckedChange = { onToggleSlideshow() },
                colors = iconSwapToggleColors,
            ) {
                Icon(
                    painter = painterResource(
                        id = if (isSlideshowPlaying) R.drawable.ic_stop else R.drawable.ic_play_arrow,
                    ),
                    contentDescription = stringResource(id = R.string.toggle_slideshow_icon_description),
                )
            }

            IconButton(onClick = onShare) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_share),
                    contentDescription = stringResource(id = R.string.share_photo_icon_description),
                )
            }
        }

        // outside the block above: a video can be favourited just as a photo can, and the only
        // buttons that cannot are the ones that act on the pixels - rotation and the face overlay
        IconToggleButton(
            checked = isFavorite,
            onCheckedChange = { onToggleFavorite() },
            // the filled heart turns the primary yellow too, as it does on the grid tiles
            colors = IconButtonDefaults.iconToggleButtonColors(
                contentColor = iconColor,
                checkedContentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Icon(
                painter = painterResource(
                    id = if (isFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
                ),
                contentDescription = stringResource(id = R.string.toggle_favorite_icon_description),
            )
        }

        IconButton(onClick = onViewDetails) {
            Icon(
                painter = painterResource(id = R.drawable.ic_keyboard_double_arrow_up),
                contentDescription = stringResource(id = R.string.view_media_details_icon_description),
            )
        }
    }
}

@Preview
@Composable
private fun ButtonBarPhotoPreview() {
    MawPhotosTheme {
        ButtonBar(
            activeMediaType = MediaType.Photo,
            isSlideshowPlaying = false,
            isFavorite = true,
            showFaceHighlights = true,
            canHighlightFaces = true,
            onRotateLeft = {},
            onRotateRight = {},
            onToggleFaceHighlights = {},
            onToggleFavorite = {},
            onToggleSlideshow = {},
            onShare = {},
            onViewDetails = {},
        )
    }
}

@Preview
@Composable
private fun ButtonBarVideoPreview() {
    MawPhotosTheme {
        ButtonBar(
            activeMediaType = MediaType.Video,
            isSlideshowPlaying = false,
            isFavorite = false,
            showFaceHighlights = false,
            canHighlightFaces = true,
            onRotateLeft = {},
            onRotateRight = {},
            onToggleFaceHighlights = {},
            onToggleFavorite = {},
            onToggleSlideshow = {},
            onShare = {},
            onViewDetails = {},
        )
    }
}
