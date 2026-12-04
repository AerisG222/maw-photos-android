package us.mikeandwan.photos.data.repository

import javax.inject.Inject
import kotlin.uuid.Uuid
import us.mikeandwan.photos.data.api.MediaApiClient

class MediaRepository
    @Inject
    constructor(
        private val api: MediaApiClient,
        private val apiErrorHandler: ApiErrorHandler,
    ) {
        companion object {
            private const val ERR_MSG_LOAD_EXIF = "Unable to load EXIF data at this time.  Please try again later."
            private const val ERR_MSG_LOAD_COMMENTS = "Unable to load comments at this time.  Please try again later."
            private const val ERR_MSG_ADD_COMMENTS = "Unable to add comments at this time.  Please try again later."
            private const val ERR_MSG_SET_RATING = "Unable to add ratings at this time.  Please try again later."
        }

        suspend fun getExifData(mediaId: Uuid) =
            apiErrorHandler.toCallStatus(api.getExifData(mediaId), ERR_MSG_LOAD_EXIF) { it }

        suspend fun getComments(mediaId: Uuid) =
            apiErrorHandler.toCallStatus(api.getComments(mediaId), ERR_MSG_LOAD_COMMENTS) { comments ->
                comments.map { it.toDomainComment() }
            }

        suspend fun addComment(
            mediaId: Uuid,
            comment: String,
        ) = apiErrorHandler.toCallStatus(
            api.addComment(mediaId, comment),
            ERR_MSG_ADD_COMMENTS,
        ) { it.toDomainComment() }

        suspend fun setFavorite(
            mediaId: Uuid,
            isFavorite: Boolean,
        ) = apiErrorHandler.toCallStatus(api.setFavorite(mediaId, isFavorite), ERR_MSG_SET_RATING) { it }
    }
