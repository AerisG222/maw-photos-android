package us.mikeandwan.photos.domain.models

/**
 * What a call outside the app came to.
 *
 * Only ever the answer to a call that has finished - repositories hand it back from suspend
 * functions, and whether something is still loading is state the screen keeps, not a third answer.
 */
sealed class ExternalCallStatus<out T> {
    data class Success<T>(
        val result: T,
    ) : ExternalCallStatus<T>()

    data class Error(
        val message: String,
        val cause: Throwable? = null,
    ) : ExternalCallStatus<Nothing>()
}
