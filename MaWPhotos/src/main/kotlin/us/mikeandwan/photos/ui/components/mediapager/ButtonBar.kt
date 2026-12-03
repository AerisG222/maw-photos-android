package us.mikeandwan.photos.ui.components.mediapager

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import us.mikeandwan.photos.R
import us.mikeandwan.photos.domain.models.MediaType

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
    val color = MaterialTheme.colorScheme.onSurface
    val toggleColors = IconButtonDefaults.iconToggleButtonColors(
        contentColor = color,
        checkedContentColor = color,
    )
    val slideshowIcon = remember(isSlideshowPlaying) {
        when {
            isSlideshowPlaying -> R.drawable.ic_stop
            else -> R.drawable.ic_play_arrow
        }
    }

    val favoriteIcon = remember(isFavorite) {
        when {
            isFavorite -> R.drawable.ic_favorite
            else -> R.drawable.ic_favorite_border
        }
    }

    Row(
        horizontalArrangement = Arrangement.Absolute.SpaceAround,
        modifier = modifier
            .padding(2.dp, 8.dp, 2.dp, 8.dp)
            .fillMaxWidth(),
    ) {
        if (activeMediaType == MediaType.Photo) {
            IconButton(onClick = onRotateLeft) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_rotate_left),
                    contentDescription = stringResource(id = R.string.rotate_left_icon_description),
                    tint = color,
                )
            }

            IconButton(onClick = onRotateRight) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_rotate_right),
                    contentDescription = stringResource(
                        id = R.string.rotate_right_icon_description,
                    ),
                    tint = color,
                )
            }

            if (canHighlightFaces) {
                // lit while the boxes are being drawn, the same way the media feed marks its own
                // filters as on
                IconToggleButton(
                    checked = showFaceHighlights,
                    onCheckedChange = { onToggleFaceHighlights() },
                    colors = IconButtonDefaults.iconToggleButtonColors(
                        contentColor = color,
                        checkedContentColor = MaterialTheme.colorScheme.primary,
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

            // toggles rather than plain buttons, so they are announced with whether they are on -
            // the icon swap alone only shows it.  the color stays put; the icon already changes.
            IconToggleButton(
                checked = isSlideshowPlaying,
                onCheckedChange = { onToggleSlideshow() },
                colors = toggleColors,
            ) {
                Icon(
                    painter = painterResource(id = slideshowIcon),
                    contentDescription = stringResource(
                        id = R.string.toggle_slideshow_icon_description,
                    ),
                )
            }

            IconButton(onClick = onShare) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_share),
                    contentDescription = stringResource(
                        id = R.string.share_photo_icon_description,
                    ),
                    tint = color,
                )
            }
        }

        // outside the block above: a video can be favourited just as a photo can, and the only
        // buttons that cannot are the ones that act on the pixels - rotation and the face overlay
        IconToggleButton(
            checked = isFavorite,
            onCheckedChange = { onToggleFavorite() },
            colors = toggleColors,
        ) {
            Icon(
                painter = painterResource(id = favoriteIcon),
                contentDescription = stringResource(
                    id = R.string.toggle_favorite_icon_description,
                ),
            )
        }

        IconButton(onClick = onViewDetails) {
            Icon(
                painter = painterResource(id = R.drawable.ic_keyboard_double_arrow_up),
                contentDescription = stringResource(
                    id = R.string.view_media_details_icon_description,
                ),
                tint = color,
            )
        }
    }
}
