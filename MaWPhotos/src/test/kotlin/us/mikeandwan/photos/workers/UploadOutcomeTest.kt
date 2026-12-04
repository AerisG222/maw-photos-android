package us.mikeandwan.photos.workers

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test
import us.mikeandwan.photos.data.api.ApiResult

class UploadOutcomeTest {
    @Test
    fun `a successful answer is uploaded`() {
        assertEquals(UploadOutcome.Uploaded, uploadOutcome(ApiResult.Success(Unit), runAttemptCount = 0))
    }

    @Test
    fun `an empty 2xx answer is still uploaded`() {
        assertEquals(UploadOutcome.Uploaded, uploadOutcome(ApiResult.Empty, runAttemptCount = 0))
    }

    @Test
    fun `a failed answer is retried rather than treated as uploaded`() {
        val error = ApiResult.Error("api error response: 500 | boom", 500)

        assertEquals(UploadOutcome.Retry, uploadOutcome(error, runAttemptCount = 0))
        assertEquals(UploadOutcome.Retry, uploadOutcome(error, runAttemptCount = UploadWorker.MAX_RETRIES - 1))
    }

    @Test
    fun `a failure is given up on once the retries are spent`() {
        val error = ApiResult.Error("api error response: 500 | boom", 500)

        assertEquals(
            UploadOutcome.GaveUp("api error response: 500 | boom", wasRejected = false),
            uploadOutcome(error, runAttemptCount = UploadWorker.MAX_RETRIES),
        )
    }

    @Test
    fun `a request the server will always refuse is given up on without retrying`() {
        listOf(400, 403, 404, 413, 415, 422).forEach { code ->
            val error = ApiResult.Error("api error response: $code | no", code)

            assertEquals(
                "status $code",
                UploadOutcome.GaveUp("api error response: $code | no", wasRejected = true),
                uploadOutcome(error, runAttemptCount = 0),
            )
        }
    }

    @Test
    fun `failures that could go differently next time are retried`() {
        listOf(401, 408, 429, 500, 502, 503).forEach { code ->
            val error = ApiResult.Error("api error response: $code | later", code)

            assertEquals("status $code", UploadOutcome.Retry, uploadOutcome(error, runAttemptCount = 0))
        }
    }

    @Test
    fun `a request that never got an answer is retried`() {
        val error = ApiResult.Error("uploadFile failed", null, IOException("connection reset"))

        assertEquals(UploadOutcome.Retry, uploadOutcome(error, runAttemptCount = 0))
    }

    @Test
    fun `giving up reports the underlying exception when there is one`() {
        val error = ApiResult.Error("uploadFile failed", null, IOException("connection reset"))

        assertEquals(
            UploadOutcome.GaveUp("connection reset", wasRejected = false),
            uploadOutcome(error, runAttemptCount = UploadWorker.MAX_RETRIES),
        )
    }

    @Test
    fun `a rejected file is described without asking the user to try again`() {
        val message = UploadOutcome.GaveUp("api error response: 413 | too large", wasRejected = true).notificationMessage()

        assertEquals("The server could not accept this file.", message)
    }

    @Test
    fun `a file that never got through asks the user to try again later`() {
        val message = UploadOutcome.GaveUp("connection reset", wasRejected = false).notificationMessage()

        assertEquals("File failed to upload after multiple attempts.  Please try again later.", message)
    }
}
