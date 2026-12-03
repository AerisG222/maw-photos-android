package us.mikeandwan.photos.domain

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import us.mikeandwan.photos.api.ApiResult
import us.mikeandwan.photos.api.CategoryApiClient
import us.mikeandwan.photos.database.YearDao
import us.mikeandwan.photos.domain.models.ExternalCallStatus
import us.mikeandwan.photos.api.Media as ApiMedia

class CategoryRepositoryTest {
    private val categoryId = Uuid.random()
    private val photo = apiMedia(categoryId)

    private lateinit var api: CategoryApiClient
    private lateinit var repository: CategoryRepository

    @Before
    fun setUp() {
        api = mockk()

        // the background pass over years still waiting for their categories has nothing to do
        val yearDao = mockk<YearDao>(relaxed = true)
        every { yearDao.getYearsNeedingInitialization() } returns flowOf(emptyList())

        repository = CategoryRepository(api, mockk(), yearDao, mockk(), mockk(), mockk(relaxed = true))

        coEvery { api.getMediaForCategory(categoryId) } returns ApiResult.Success(listOf(photo))
    }

    // the grid and the pager over a category read the same list, so a favorite toggled in the pager
    // is already showing in the grid when the user goes back to it
    @Test
    fun `a change to one item reaches whoever is reading the category`() = runTest {
        repository.loadMedia(categoryId)

        val toggled = repository.getMedia(categoryId).first().single().copy(isFavorite = true)

        repository.updateMedia(toggled)

        assertEquals(listOf(toggled), repository.getMedia(categoryId).first())
    }

    @Test
    fun `a category already held is not asked for again`() = runTest {
        repository.loadMedia(categoryId)

        val second = repository.loadMedia(categoryId)

        assertTrue(second is ExternalCallStatus.Success)
        coVerify(exactly = 1) { api.getMediaForCategory(categoryId) }
    }

    @Test
    fun `the category looked at least recently is the one let go`() = runTest {
        val others = List(8) { Uuid.random() }

        others.forEach { coEvery { api.getMediaForCategory(it) } returns ApiResult.Success(listOf(apiMedia(it))) }

        repository.loadMedia(categoryId)
        others.forEach { repository.loadMedia(it) }

        // eight more than the first means the first has gone, and has to be fetched again
        repository.loadMedia(categoryId)

        coVerify(exactly = 2) { api.getMediaForCategory(categoryId) }
    }

    private fun apiMedia(categoryId: Uuid) =
        ApiMedia(
            id = Uuid.random(),
            categoryId = categoryId,
            type = "photo",
            isFavorite = false,
        )
}
