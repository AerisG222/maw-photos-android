package us.mikeandwan.photos.data.repository

import app.cash.turbine.test
import io.mockk.mockk
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ErrorRepositoryTest {
    private val clock = TestTimeSource()
    private val repository = ErrorRepository(mockk(relaxed = true), UnconfinedTestDispatcher()).also { it.timeSource = clock }

    @Test
    fun `a burst of the same message is shown once`() =
        runTest {
            repository.errors.test {
                repeat(5) { repository.showError("Unable to load categories") }
                repository.showError("done")

                assertEquals("Unable to load categories", awaitItem())
                assertEquals("done", awaitItem())
                expectNoEvents()
            }
        }

    @Test
    fun `the same message is shown again once the window has passed`() =
        runTest {
            repository.errors.test {
                repository.showError("Unable to load media")
                clock += 11.seconds
                repository.showError("Unable to load media")

                assertEquals("Unable to load media", awaitItem())
                assertEquals("Unable to load media", awaitItem())
            }
        }

    @Test
    fun `a different message in between does not hold the first back`() =
        runTest {
            repository.errors.test {
                repository.showError("a")
                repository.showError("b")
                repository.showError("a")

                assertEquals("a", awaitItem())
                assertEquals("b", awaitItem())
                assertEquals("a", awaitItem())
            }
        }

    @Test
    fun `a message raised before anyone collects is not replayed to a later collector`() =
        runTest {
            repository.showError("stale")

            repository.errors.test {
                repository.showError("fresh")

                assertEquals("fresh", awaitItem())
                expectNoEvents()
            }
        }
}
