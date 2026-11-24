package us.mikeandwan.photos.ui.components.videoplayer

import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import us.mikeandwan.photos.domain.models.Media
import us.mikeandwan.photos.domain.models.MediaType
import us.mikeandwan.photos.ui.shared.getMediaUrl
import us.mikeandwan.photos.ui.shared.getVideoPosterUrl

/**
 * A video in the pager.
 *
 * Only the page that is actually being looked at gets a player. The pager keeps its neighbours
 * composed so a swipe is instant, and a player for each of them would be preparing - and buffering
 * over the network - a video nobody has landed on. Every other page shows the video's poster, which
 * is what a swipe passing over it needs, and the player is released as soon as the page stops being
 * the active one.
 */
@Composable
fun VideoPlayer(
    activeMedia: Media,
    videoPlayerHttpDataSourceFactory: HttpDataSource.Factory,
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
    if (activeMedia.type != MediaType.Video) {
        return
    }

    if (isActive) {
        ActiveVideoPlayer(activeMedia, videoPlayerHttpDataSourceFactory, modifier)
    } else {
        AsyncImage(
            model = activeMedia.getVideoPosterUrl(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ActiveVideoPlayer(
    activeMedia: Media,
    videoPlayerHttpDataSourceFactory: HttpDataSource.Factory,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val exoPlayer = remember(activeMedia.id) {
        ExoPlayer
            .Builder(context)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(context)
                    .setDataSourceFactory(videoPlayerHttpDataSourceFactory),
            ).setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(activeMedia.getMediaUrl()))
                prepare()
                // playWhenReady = true
            }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = {
            PlayerView(context).apply {
                this.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            }
        },
        // set on update as well as on creation: the view outlives the player when the page is
        // handed another video, and would otherwise go on showing the one it was made with
        update = { it.player = exoPlayer },
    )
}
