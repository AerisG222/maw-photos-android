package us.mikeandwan.photos.domain.services

import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import us.mikeandwan.photos.data.repository.MediaRepository
import us.mikeandwan.photos.domain.models.Comment
import us.mikeandwan.photos.domain.models.ExternalCallStatus
import us.mikeandwan.photos.domain.models.Media

@ViewModelScoped
class MediaCommentService
    @Inject
    constructor(
        private val mediaRepository: MediaRepository,
    ) {
        private val _comments = MutableStateFlow(emptyList<Comment>())
        val comments = _comments.asStateFlow()

        suspend fun fetchCommentDetails(media: Media) {
            _comments.value = when (val status = mediaRepository.getComments(media.id)) {
                is ExternalCallStatus.Error -> emptyList()
                is ExternalCallStatus.Success -> status.result
            }
        }

        suspend fun addComment(
            media: Media,
            comment: String,
        ) {
            if (comment.isNotBlank()) {
                val result = mediaRepository.addComment(media.id, comment)

                if (result is ExternalCallStatus.Success) {
                    _comments.update { list -> list + result.result }
                }
            }
        }
    }
