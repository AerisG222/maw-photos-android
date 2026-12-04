package us.mikeandwan.photos.data.repository

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import us.mikeandwan.photos.data.api.ApiResult
import us.mikeandwan.photos.domain.models.ExternalCallStatus

class ApiCallStatusTest {
    private val handled = ExternalCallStatus.Error("handled")
    private val apiErrorHandler = mockk<ApiErrorHandler> {
        coEvery { handleError(any(), any()) } returns handled
        coEvery { handleEmpty(any(), any()) } returns handled
    }

    @Test
    fun `an answer is what onSuccess makes of it`() = runTest {
        val status = apiErrorHandler.toCallStatus(ApiResult.Success(listOf(1, 2)), "msg") { it.sum() }

        assertEquals(ExternalCallStatus.Success(3), status)
        coVerify(exactly = 0) { apiErrorHandler.handleError(any(), any()) }
        coVerify(exactly = 0) { apiErrorHandler.handleEmpty(any(), any()) }
    }

    @Test
    fun `a failure is handled with the message, and onSuccess never runs`() = runTest {
        val error = ApiResult.Error("boom", 500)
        var ran = false

        val status = apiErrorHandler.toCallStatus(error, "msg") { _: Int -> ran = true }

        assertEquals(handled, status)
        assertFalse(ran)
        coVerify(exactly = 1) { apiErrorHandler.handleError(error, "msg") }
    }

    @Test
    fun `a body-less answer is a failure unless onEmpty says otherwise`() = runTest {
        val failed = apiErrorHandler.toCallStatus(ApiResult.Empty, "msg") { it: List<Int> -> it }
        val ordinary = apiErrorHandler.toCallStatus(ApiResult.Empty, "msg", onEmpty = { emptyList() }) { it: List<Int> -> it }

        assertEquals(handled, failed)
        assertEquals(ExternalCallStatus.Success(emptyList<Int>()), ordinary)
        coVerify(exactly = 1) { apiErrorHandler.handleEmpty(ApiResult.Empty, "msg") }
    }
}
