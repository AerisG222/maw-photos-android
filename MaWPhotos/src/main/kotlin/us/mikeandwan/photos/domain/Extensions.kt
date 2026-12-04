package us.mikeandwan.photos.domain

import us.mikeandwan.photos.domain.models.Category
import us.mikeandwan.photos.domain.models.Media
import us.mikeandwan.photos.domain.models.MediaFile
import us.mikeandwan.photos.domain.models.MediaFileType
import us.mikeandwan.photos.domain.models.Scale

fun Category.findTeaserImage(largerSize: Boolean): MediaFile = findTeaserImage(teaser, largerSize)

fun Media.findTeaserImage(largerSize: Boolean): MediaFile = findTeaserImage(files, largerSize)

fun findTeaserImage(
    files: List<MediaFile>,
    largerSize: Boolean,
): MediaFile {
    val code = if (largerSize) "qvg-fill" else "qqvg-fill"

    return files.find {
        (it.type == MediaFileType.Photo || it.type == MediaFileType.VideoPoster) &&
            it.scale.code == code
    }
        ?: MediaFile(
            scale = Scale(code, 0, 0, false),
            type = MediaFileType.Photo,
            path = "",
        )
}
