package us.mikeandwan.photos.domain

import javax.inject.Inject
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.flow
import us.mikeandwan.photos.api.ApiResult
import us.mikeandwan.photos.api.MediaApiClient
import us.mikeandwan.photos.domain.models.ExternalCallStatus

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

        fun getExifData(mediaId: Uuid) =
            flow {
                emit(ExternalCallStatus.Loading)

                emit(apiErrorHandler.toCallStatus(api.getExifData(mediaId), ERR_MSG_LOAD_EXIF) { it })
            }

        fun getComments(mediaId: Uuid) =
            flow {
                emit(ExternalCallStatus.Loading)

                val status = apiErrorHandler.toCallStatus(api.getComments(mediaId), ERR_MSG_LOAD_COMMENTS) { comments ->
                    comments.map { it.toDomainComment() }
                }

                emit(status)
            }

        fun addComment(
            mediaId: Uuid,
            comment: String,
        ) = flow {
            emit(ExternalCallStatus.Loading)

            emit(
                apiErrorHandler.toCallStatus(
                    api.addComment(mediaId, comment),
                    ERR_MSG_ADD_COMMENTS,
                ) { it.toDomainComment() },
            )
        }

        fun setFavorite(
            mediaId: Uuid,
            isFavorite: Boolean,
        ) = flow {
            emit(ExternalCallStatus.Loading)

            emit(apiErrorHandler.toCallStatus(api.setFavorite(mediaId, isFavorite), ERR_MSG_SET_RATING) { it })
        }
    }
