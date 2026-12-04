package us.mikeandwan.photos.data.repository

import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber
import us.mikeandwan.photos.data.api.ApiResult
import us.mikeandwan.photos.domain.models.ExternalCallStatus
import us.mikeandwan.photos.ui.shared.toExternalCallStatus

@Singleton
class ApiErrorHandler
    @Inject
    constructor(
        private val errorRepository: ErrorRepository,
    ) {
        suspend fun handleError(
            error: ApiResult.Error,
            message: String?,
        ): ExternalCallStatus<Nothing> {
            val detailedLog =
                "API Error: ${error.exception?.message ?: "Unknown error"}\nCode: ${error.errorCode}\nMessage: ${error.error}"
            errorRepository.logError(detailedLog, error.exception)

            if (error.isUnauthorized()) {
                Timber.i("ApiErrorHandler::handleError: Unauthorized")
            } else if (!message.isNullOrBlank()) {
                Timber.i("ApiErrorHandler::handleError: $message")
                errorRepository.showError(message)
            }

            return error.toExternalCallStatus()
        }

        suspend fun handleEmpty(
            empty: ApiResult.Empty,
            message: String? = null,
        ): ExternalCallStatus<Nothing> {
            val detailedLog = "API Empty Result"
            errorRepository.logError(detailedLog)

            if (!message.isNullOrBlank()) {
                errorRepository.showError(message)
            }

            return empty.toExternalCallStatus()
        }
    }
