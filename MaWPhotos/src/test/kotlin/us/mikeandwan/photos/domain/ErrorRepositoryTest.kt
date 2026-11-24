package us.mikeandwan.photos.domain

import io.mockk.mockk
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ErrorRepositoryTest {
    private val clock = TestTimeSource()
    private val repository = ErrorRepository(mockk(relaxed = true)).also { it.timeSource = clock }

    private fun kotlinx.coroutines.test.TestScope.collect(
        count: Int,
        into: MutableList<String>,
    ) = launch(UnconfinedTestDispatcher(testScheduler)) {
        repository.errors.take(count).toList(into)
    }

    @Test
    fun `a burst of the same message is shown once`() =
        runTest {
            val received = mutableListOf<String>()
            val collector = collect(2, received)

            repeat(5) { repository.showError("Unable to load categories") }
            repository.showError("done")
            collector.join()

            assertEquals(listOf("Unable to load categories", "done"), received)
        }

    @Test
    fun `the same message is shown again once the window has passed`() =
        runTest {
            val received = mutableListOf<String>()
            val collector = collect(2, received)

            repository.showError("Unable to load media")
            clock += 11.seconds
            repository.showError("Unable to load media")
            collector.join()

            assertEquals(listOf("Unable to load media", "Unable to load media"), received)
        }

    @Test
    fun `a different message in between does not hold the first back`() =
        runTest {
            val received = mutableListOf<String>()
            val collector = collect(3, received)

            repository.showError("a")
            repository.showError("b")
            repository.showError("a")
            collector.join()

            assertEquals(listOf("a", "b", "a"), received)
        }

    @Test
    fun `a message raised before anyone collects is not replayed to a later collector`() =
        runTest {
            repository.showError("stale")

            val received = mutableListOf<String>()
            val collector = collect(1, received)

            repository.showError("fresh")
            collector.join()

            assertEquals(listOf("fresh"), received)
        }
}
