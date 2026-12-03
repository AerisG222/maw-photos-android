package us.mikeandwan.photos.domain

import java.net.HttpURLConnection
import us.mikeandwan.photos.api.ApiResult
import us.mikeandwan.photos.domain.models.Category
import us.mikeandwan.photos.domain.models.Clan
import us.mikeandwan.photos.domain.models.Comment
import us.mikeandwan.photos.domain.models.DetectedFace
import us.mikeandwan.photos.domain.models.Media
import us.mikeandwan.photos.domain.models.MediaFile
import us.mikeandwan.photos.domain.models.MediaFileType
import us.mikeandwan.photos.domain.models.MediaType
import us.mikeandwan.photos.domain.models.Person
import us.mikeandwan.photos.domain.models.Place
import us.mikeandwan.photos.domain.models.PlaceAncestor
import us.mikeandwan.photos.domain.models.PlaceKind
import us.mikeandwan.photos.domain.models.Scale
import us.mikeandwan.photos.domain.models.SearchHistory
import us.mikeandwan.photos.api.Category as ApiCategory
import us.mikeandwan.photos.api.Clan as ApiClan
import us.mikeandwan.photos.api.Comment as ApiComment
import us.mikeandwan.photos.api.Face as ApiFace
import us.mikeandwan.photos.api.Media as ApiMedia
import us.mikeandwan.photos.api.MediaFile as ApiMediaFile
import us.mikeandwan.photos.api.Person as ApiPerson
import us.mikeandwan.photos.api.Place as ApiPlace
import us.mikeandwan.photos.api.PlaceAncestor as ApiPlaceAncestor
import us.mikeandwan.photos.database.CategoryDetail as DbCategoryDetail
import us.mikeandwan.photos.database.MediaFileAndScale as DbMediaFileAndScale
import us.mikeandwan.photos.database.Scale as DbScale
import us.mikeandwan.photos.database.SearchHistory as DbSearchHistory

fun DbCategoryDetail.toDomainCategory(): Category =
    Category(
        id = category.id,
        year = category.year,
        name = category.name,
        effectiveDate = category.effectiveDate,
        modified = category.modified,
        isFavorite = category.isFavorite,
        teaser = mediaFiles.mapNotNull { it.toDomainMediaFile() },
        mediaTypes = category.mediaTypes.mapNotNull { getMediaType(it) },
    )

// null for a type this build does not know, the same as every other mapping below
fun DbMediaFileAndScale.toDomainMediaFile(): MediaFile? =
    getMediaFileType(mediaFile.type)?.let { type ->
        MediaFile(
            scale = scale.toDomainScale(),
            type = type,
            path = mediaFile.path,
        )
    }

// the server can learn a new kind of file before this app does.  an unknown one is left out rather
// than thrown on: throwing inside a listing's mapping loses the whole page, every item the app
// could have shown along with the one it could not.
private fun getMediaFileType(type: String): MediaFileType? =
    when (type) {
        "photo" -> MediaFileType.Photo
        "video" -> MediaFileType.Video
        "video-poster" -> MediaFileType.VideoPoster
        else -> null
    }

fun DbScale.toDomainScale(): Scale =
    Scale(
        code = code,
        width = width,
        height = height,
        fillsDimensions = fillsDimensions,
    )

fun ApiCategory.toDomainCategory(): Category =
    Category(
        id = id,
        year = effectiveDate.year,
        name = name,
        effectiveDate = effectiveDate,
        modified = modified,
        isFavorite = isFavorite,
        teaser = teaser.files.mapNotNull { it.toDomainMediaFile() },
        mediaTypes = mediaTypes.mapNotNull { getMediaType(it) },
        mediaCount = mediaCount,
    )

// null for media of a type this build cannot show - see getMediaFileType
fun ApiMedia.toDomainMedia(): Media? =
    getMediaType(type)?.let { mediaType ->
        Media(
            id = id,
            categoryId = categoryId,
            type = mediaType,
            isFavorite = isFavorite,
            files = files.mapNotNull { it.toDomainMediaFile() },
        )
    }

// todo: we fake this here as we really only use the code - we try to reduce payload size by excluding scale info,
// but very inconvenient to have to query our db for this and trying not to settle for a static lookup...
fun ApiMediaFile.toDomainMediaFile(): MediaFile? =
    getMediaFileType(type)?.let { fileType ->
        MediaFile(
            scale = Scale(scale, 0, 0, false),
            type = fileType,
            path = path,
        )
    }

private fun getMediaType(type: String): MediaType? =
    when (type) {
        "photo" -> MediaType.Photo
        "video" -> MediaType.Video
        else -> null
    }

fun ApiPerson.toDomainPerson(): Person =
    Person(
        id = id,
        name = name,
        preferredFaceUrl = preferredFaceUrl,
        mediaCount = mediaCount,
        isFavorite = isFavorite,
    )

fun ApiClan.toDomainClan(): Clan =
    Clan(
        id = id,
        name = name,
        members = members.map { it.toDomainPerson() },
    )

fun ApiPlace.toDomainPlace(): Place =
    Place(
        id = id,
        parentId = parentId,
        kind = PlaceKind.fromApi(kind),
        name = name,
        mediaCount = mediaCount,
        coverUrl = coverUrl,
        childCount = childCount,
    )

// the slug, the parent and the depth are all dropped: the slug addresses a place in web urls, and
// the chain arrives in order, so nothing here has to re-derive where a rung sits
fun ApiPlaceAncestor.toDomainPlaceAncestor(): PlaceAncestor =
    PlaceAncestor(
        id = id,
        kind = PlaceKind.fromApi(kind),
        name = name,
    )

fun ApiFace.toDomainDetectedFace(): DetectedFace =
    DetectedFace(
        id = id,
        personId = personId,
        boxX = boxX,
        boxY = boxY,
        boxWidth = boxWidth,
        boxHeight = boxHeight,
    )

fun ApiComment.toDomainComment(): Comment =
    Comment(
        commentId = commentId,
        created = created,
        createdBy = createdBy,
        modified = modified,
        body = body,
    )

fun DbSearchHistory.toDomainSearchHistory(): SearchHistory =
    SearchHistory(
        term = term,
        searchDate = searchDate,
    )

fun ApiResult.Error.isUnauthorized(): Boolean = errorCode == HttpURLConnection.HTTP_UNAUTHORIZED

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
