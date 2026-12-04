package us.mikeandwan.photos.ui.shared

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import us.mikeandwan.photos.data.api.ApiResult
import us.mikeandwan.photos.domain.findTeaserImage
import us.mikeandwan.photos.domain.models.Category
import us.mikeandwan.photos.domain.models.ExternalCallStatus
import us.mikeandwan.photos.domain.models.Media
import us.mikeandwan.photos.domain.models.MediaFileType
import us.mikeandwan.photos.ui.components.mediagrid.MediaGridItem

// the smaller of the two published teasers: the grid draws one size everywhere now, and it is the
// size the small teaser was cut for
fun Media.toMediaGridItem(): MediaGridItem<Media> =
    MediaGridItem(
        this.id,
        this.findTeaserImage(largerSize = false).path,
        listOf(this.type),
        this,
        this.isFavorite,
    )

val preferredMediaScales = arrayOf("qhd", "full-hd", "nhd", "qvg")

fun Media.getMediaUrl(): String {
    for (scale in preferredMediaScales) {
        this.files.find { it.scale.code == scale && it.type != MediaFileType.VideoPoster }?.let {
            return it.path
        }
    }

    return ""
}

// the still a video page shows until it is the one being looked at - at the pager's own scales, so
// it is not the cropped grid teaser stretched to the screen, and that teaser only if nothing else is
fun Media.getVideoPosterUrl(): String {
    for (scale in preferredMediaScales) {
        this.files.find { it.scale.code == scale && it.type == MediaFileType.VideoPoster }?.let {
            return it.path
        }
    }

    return this.findTeaserImage(largerSize = true).path
}

fun Category.toMediaGridItem(
    // what the tile says it is, when the screen listing it asks for anything.  built by the caller
    // rather than here: the feeds offer a choice and search always labels its results, while a
    // category listed among its own year's needs no label, as the year would say nothing
    label: String? = null,
): MediaGridItem<Category> =
    MediaGridItem(
        this.id,
        this.findTeaserImage(largerSize = false).path,
        this.mediaTypes,
        this,
        this.isFavorite,
        label,
    )

fun <T> ApiResult<T>.toExternalCallStatus(): ExternalCallStatus<T> =
    when (this) {
        is ApiResult.Success -> ExternalCallStatus.Success(this.result)
        is ApiResult.Empty -> ExternalCallStatus.Error("Unexpected result")
        is ApiResult.Error -> ExternalCallStatus.Error(this.error, this.exception)
    }

fun Context.areNotificationsPermitted(): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }
    return true
}
