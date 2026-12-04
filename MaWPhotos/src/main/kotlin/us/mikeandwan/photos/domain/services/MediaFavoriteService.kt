package us.mikeandwan.photos.domain.services

import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import us.mikeandwan.photos.data.repository.MediaRepository
import us.mikeandwan.photos.domain.models.ExternalCallStatus
import us.mikeandwan.photos.domain.models.Media

@ViewModelScoped
class MediaFavoriteService
    @Inject
    constructor(
        private val mediaRepository: MediaRepository,
    ) {
        private val _isFavorite = MutableStateFlow(false)
        val isFavorite = _isFavorite.asStateFlow()

        suspend fun setIsFavorite(
            media: Media,
            isFavorite: Boolean,
        ): Boolean {
            if (mediaRepository.setFavorite(media.id, isFavorite) !is ExternalCallStatus.Success) {
                return media.isFavorite
            }

            _isFavorite.value = isFavorite

            return isFavorite
        }
    }
