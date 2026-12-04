package us.mikeandwan.photos.domain.services

import dagger.hilt.android.scopes.ViewModelScoped
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonElement
import us.mikeandwan.photos.data.repository.MediaRepository
import us.mikeandwan.photos.domain.models.ExternalCallStatus
import us.mikeandwan.photos.domain.models.Media

@ViewModelScoped
class MediaExifService
    @Inject
    constructor(
        private val mediaRepository: MediaRepository,
    ) {
        private val _exif = MutableStateFlow<JsonElement?>(null)
        val exif = _exif.asStateFlow()

        suspend fun fetchExifDetails(media: Media) {
            _exif.value = (mediaRepository.getExifData(media.id) as? ExternalCallStatus.Success<JsonElement>)?.result
        }
    }
