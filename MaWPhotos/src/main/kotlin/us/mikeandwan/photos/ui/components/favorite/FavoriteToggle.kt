package us.mikeandwan.photos.ui.components.favorite

import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * The small heart laid over the corner of a tile, for the grids where an [IconToggleButton]'s full
 * size would cover too much of the picture underneath.
 *
 * The visible badge stays small, but what can be touched is the full minimum interactive size,
 * reaching in from the corner the badge sits in, and it is announced as a checkbox with its state -
 * a plain clickable heart says neither that it toggles nor whether it is on.
 *
 * [IconToggleButton]: androidx.compose.material3.IconToggleButton
 */
@Composable
fun FavoriteToggle(
    isFavorite: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    // which corner of the touch target the badge is drawn in - the corner of the tile it is laid over
    badgeAlignment: Alignment = Alignment.TopEnd,
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = badgeAlignment,
        modifier = modifier
            // the touch target is the box, so it is sized here rather than with
            // minimumInteractiveComponentSize, which would centre the badge in it
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .toggleable(
                value = isFavorite,
                interactionSource = interactionSource,
                // drawn on the badge below instead, so the ripple is the shape of what was tapped
                indication = null,
                role = Role.Checkbox,
                onValueChange = {
                    haptics.performHapticFeedback(
                        if (isFavorite) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
                    )
                    onToggle()
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .padding(2.dp)
                .clip(CircleShape)
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = CircleShape,
                ).indication(interactionSource, ripple()),
        ) {
            FavoriteIcon(
                isFavorite = isFavorite,
                modifier = Modifier
                    .padding(6.dp)
                    .size(16.dp),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FavoriteTogglePreview() {
    FavoriteToggle(isFavorite = true, onToggle = {})
}
