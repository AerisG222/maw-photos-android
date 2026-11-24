package us.mikeandwan.photos.ui.components.scaffolds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** How tall the button bar along the bottom is, for content that has to sit clear of it. */
val ItemPagerBottomBarHeight = 48.dp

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

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .height(ItemPagerBottomBarHeight)
                .fillMaxWidth()
                .background(color = bgColor),
        ) {
            bottomBarContent()
        }

        if (showDetails) {
            detailSheetContent()
        }
    }
}
