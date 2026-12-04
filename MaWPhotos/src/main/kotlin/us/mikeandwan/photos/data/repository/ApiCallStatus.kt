package us.mikeandwan.photos.data.repository

import us.mikeandwan.photos.data.api.ApiResult
import us.mikeandwan.photos.domain.models.ExternalCallStatus

/**
 * What a call to the API comes to: what [onSuccess] makes of its answer, or the failure, logged and
 * - with an [errorMessage] - shown the way every other failed call is.
 *
 * A body-less answer is a failure like any other unless [onEmpty] says what it means instead: for a
 * listing, say, it is often just an ordinary answer with nothing in it.
 *
 * An extension rather than a member so that a test mocking [ApiErrorHandler] still sees, and can
 * still verify, the [ApiErrorHandler.handleError] and [ApiErrorHandler.handleEmpty] it goes through.
 */
suspend fun <T, R> ApiErrorHandler.toCallStatus(
    result: ApiResult<T>,
    errorMessage: String?,
    onEmpty: (suspend () -> R)? = null,
    onSuccess: suspend (T) -> R,
): ExternalCallStatus<R> =
    when (result) {
        is ApiResult.Error -> {
            handleError(result, errorMessage)
        }

        is ApiResult.Empty -> {
            if (onEmpty != null) {
                ExternalCallStatus.Success(onEmpty())
            } else {
                handleEmpty(result, errorMessage)
            }
        }

        is ApiResult.Success -> {
            ExternalCallStatus.Success(onSuccess(result.result))
        }
    }
