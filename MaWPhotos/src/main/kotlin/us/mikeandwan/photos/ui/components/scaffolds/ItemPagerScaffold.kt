package us.mikeandwan.photos.ui.components.scaffolds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * How far up from the bottom the floating button bar reaches, for content that has to sit clear of
 * it.
 */
val ItemPagerBottomBarHeight = FloatingToolbarDefaults.ContainerSize + FloatingToolbarDefaults.ScreenOffset

@Composable
fun ItemPagerScaffold(
    modifier: Modifier = Modifier,
    showDetails: Boolean = false,
    topLeftContent: @Composable () -> Unit = {},
    topRightContent: @Composable () -> Unit = {},
    bottomBarContent: @Composable () -> Unit = {},
    detailSheetContent: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val bgColor = MaterialTheme.colorScheme.primaryContainer

    Box(modifier = modifier.fillMaxSize()) {
        content()

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(color = bgColor),
        ) {
            topLeftContent()
            Spacer(Modifier.weight(1f))
            topRightContent()
        }

        // floats over the content rather than taking a strip of the screen, so it is only as wide
        // as its buttons and the item shows around it
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = FloatingToolbarDefaults.ScreenOffset),
        ) {
            bottomBarContent()
        }

        if (showDetails) {
            detailSheetContent()
        }
    }
}
