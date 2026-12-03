package us.mikeandwan.photos.ui.components.loading

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import us.mikeandwan.photos.ui.theme.MawPhotosTheme

/**
 * Shown while a screen has nothing to draw yet.  The expressive loading indicator, whose morphing
 * shapes read as activity for waits of any length, in place of the plain spinner.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Loading(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxSize(),
    ) {
        LoadingIndicator(modifier = Modifier.size(64.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun LoadingPreview() {
    MawPhotosTheme {
        Loading()
    }
}
