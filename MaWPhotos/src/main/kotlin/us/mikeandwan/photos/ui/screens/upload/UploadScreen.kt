package us.mikeandwan.photos.ui.screens.upload

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlin.uuid.Uuid
import us.mikeandwan.photos.R
import us.mikeandwan.photos.ui.components.mediagrid.MediaGrid
import us.mikeandwan.photos.ui.components.mediagrid.MediaGridItem
import us.mikeandwan.photos.ui.components.mediagrid.rememberMediaGridState

@Composable
fun UploadScreen(
    uiState: UploadUiState,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberMediaGridState(
        gridItems = uiState.filesToUpload.mapIndexed { _, file ->
            MediaGridItem(Uuid.random(), file.path, emptyList(), file)
        },
        onSelectGridItem = { },
    )

    // one root, showing either the queue or - when there is nothing in it - the share icon that says
    // how things get here.  the two used to be drawn on top of each other, the icon showing through
    // around a short queue.
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxSize(),
    ) {
        if (uiState.filesToUpload.isEmpty()) {
            Image(
                painter = painterResource(R.drawable.ic_share),
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                contentDescription = stringResource(id = R.string.share_photo_icon_description),
                modifier = Modifier
                    .padding(40.dp)
                    .fillMaxSize(),
            )
        } else {
            MediaGrid(gridState, modifier = Modifier.fillMaxSize())
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun UploadScreenEmptyPreview() {
    UploadScreen(
        uiState = UploadUiState(filesToUpload = emptyList(), isLoading = false),
    )
}
