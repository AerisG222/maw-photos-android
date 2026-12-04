package us.mikeandwan.photos.data.api

import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class BaseApiClientTest {
    private class TestClient : BaseApiClient() {
        suspend fun <T> call(apiCall: suspend () -> Response<T>): ApiResult<T> = makeApiCall("test", apiCall)
    }

    private val client = TestClient()

    @Test
    fun `a successful response is a success`() =
        runTest {
            assertEquals(ApiResult.Success("ok"), client.call { Response.success("ok") })
        }

    @Test
    fun `a failure to get an answer is an error carrying what went wrong`() =
        runTest {
            val failure = IOException("connection reset")

            val result = client.call<String> { throw failure }

            assertTrue(result is ApiResult.Error)
            assertSame(failure, (result as ApiResult.Error).exception)
        }

    @Test(expected = CancellationException::class)
    fun `cancellation is rethrown rather than turned into an error`() =
        runTest {
            client.call<String> { throw CancellationException("cancelled") }
        }
}
