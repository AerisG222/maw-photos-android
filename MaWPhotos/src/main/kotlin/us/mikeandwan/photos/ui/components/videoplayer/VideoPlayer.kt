package us.mikeandwan.photos.ui.components.videoplayer

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import androidx.media3.ui.compose.material3.indicator.DurationText
import androidx.media3.ui.compose.material3.indicator.PositionText
import androidx.media3.ui.compose.material3.indicator.ProgressSlider
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import coil3.compose.AsyncImage
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import us.mikeandwan.photos.domain.models.Media
import us.mikeandwan.photos.domain.models.MediaType
import us.mikeandwan.photos.ui.components.scaffolds.ItemPagerBottomBarHeight
import us.mikeandwan.photos.ui.shared.getMediaUrl
import us.mikeandwan.photos.ui.shared.getVideoPosterUrl
import us.mikeandwan.photos.ui.theme.MawPhotosTheme

// how long the controls stay up over a playing video once nobody is touching them
private val CONTROLS_TIMEOUT = 3.seconds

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
        VideoPoster(activeMedia, modifier)
    }
}

@Composable
private fun VideoPoster(
    media: Media,
    modifier: Modifier = Modifier,
) {
    AsyncImage(
        model = media.getVideoPosterUrl(),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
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
            }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    val isPlaying = !rememberPlayPauseButtonState(exoPlayer).showPlay
    var showControls by remember(exoPlayer) { mutableStateOf(true) }

    // counts touches on the controls, so dragging the slider or pressing a button keeps them up
    var interactions by remember(exoPlayer) { mutableIntStateOf(0) }

    // a paused or finished video always offers the controls back, since play is the only way on
    LaunchedEffect(isPlaying) {
        if (!isPlaying) {
            showControls = true
        }
    }

    // over a playing video they get out of the way once left alone
    LaunchedEffect(isPlaying, showControls, interactions) {
        if (isPlaying && showControls) {
            delay(CONTROLS_TIMEOUT)
            showControls = false
        }
    }

    Box(modifier = modifier) {
        ContentFrame(
            player = exoPlayer,
            // a texture rather than a surface view, so the video turns and fades with its page as
            // the pager swipes - a surface view draws outside compose's layers and would stay put
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            contentScale = ContentScale.Fit,
            // the poster the neighbouring pages show, so landing on the page does not flash black
            // while the first frame decodes
            shutter = { VideoPoster(activeMedia, Modifier.fillMaxSize()) },
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = null, indication = null) {
                    showControls = !showControls
                },
        )

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = ItemPagerBottomBarHeight),
        ) {
            VideoControls(
                player = exoPlayer,
                modifier = Modifier.pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            // watched on the way down rather than consumed, so the controls still
                            // get every touch themselves
                            awaitPointerEvent(PointerEventPass.Initial)
                            interactions++
                        }
                    }
                },
            )
        }
    }
}

/**
 * Play and pause, where the video is, and a slider to move through it - floating over the bottom of
 * the video, in the colours of the pager's own bars.
 */
@OptIn(UnstableApi::class)
@Composable
private fun VideoControls(
    player: Player?,
    modifier: Modifier = Modifier,
) {
    // the same colours the pager's button bar uses over this background: onPrimaryContainer is all
    // but the background itself in the dark theme, so the bar's own icons use onSurface, and primary
    // marks what is active - here play, which matches the slider beside it
    val contentColor = MaterialTheme.colorScheme.onSurface
    val activeColor = MaterialTheme.colorScheme.primary

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
        contentColor = contentColor,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            PlayPauseButton(player = player, tint = activeColor)
            PositionText(player = player, color = contentColor)
            ProgressSlider(
                player = player,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            )
            DurationText(
                player = player,
                color = contentColor,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun VideoControlsPreview() {
    MawPhotosTheme(useDarkTheme = false) {
        VideoControls(player = null)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun VideoControlsDarkPreview() {
    MawPhotosTheme(useDarkTheme = true) {
        VideoControls(player = null)
    }
}
