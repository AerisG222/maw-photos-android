package us.mikeandwan.photos.data.repository

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlin.uuid.Uuid
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import us.mikeandwan.photos.data.api.ApiResult
import us.mikeandwan.photos.data.api.PlaceApiClient
import us.mikeandwan.photos.domain.models.ExternalCallStatus
import us.mikeandwan.photos.domain.models.PlaceKind
import us.mikeandwan.photos.data.api.Place as ApiPlace

class PlaceRepositoryTest {
    private lateinit var api: PlaceApiClient
    private lateinit var apiErrorHandler: ApiErrorHandler
    private lateinit var repository: PlaceRepository

    private val countryId = Uuid.random()
    private val stateId = Uuid.random()

    @Before
    fun setUp() {
        api = mockk()
        apiErrorHandler = mockk(relaxed = true)
        repository = PlaceRepository(api, apiErrorHandler)
    }

    @Test
    fun `only the root listing describes the countries`() = runTest {
        coEvery { api.getPlaces(null) } returns
            ApiResult.Success(listOf(place(id = countryId, name = "United States", kind = "country")))
        coEvery { api.getPlaces(countryId) } returns
            ApiResult.Success(listOf(place(name = "Massachusetts", kind = "state")))

        repository.getPlaces()

        assertEquals(listOf("United States"), repository.countries.value.map { it.name })

        // drilling in answers about one country rather than about the root, and must not leave the
        // rail listing whatever level was last opened
        repository.getPlaces(countryId)

        assertEquals(listOf("United States"), repository.countries.value.map { it.name })
    }

    @Test
    fun `every place that comes back is remembered, whichever read it came from`() = runTest {
        coEvery { api.getPlaces(null) } returns
            ApiResult.Success(listOf(place(id = countryId, name = "United States", kind = "country")))
        coEvery { api.getPlace(stateId) } returns
            ApiResult.Success(place(id = stateId, name = "Massachusetts", kind = "state"))

        repository.getPlaces()
        repository.getPlace(stateId)

        assertEquals(setOf(countryId, stateId), repository.placesById.value.keys)
        assertEquals(PlaceKind.State, repository.placesById.value[stateId]?.kind)
    }

    @Test
    fun `a place that is gone is reported without being mistaken for an empty one`() = runTest {
        coEvery { api.getPlace(stateId) } returns ApiResult.Error("gone", 404)

        val status = repository.getPlace(stateId)

        assertTrue(status is ExternalCallStatus.Error)
        assertTrue(repository.placesById.value.isEmpty())
    }

    @Test
    fun `a level with nothing in it is an answer rather than a failure`() = runTest {
        coEvery { api.getPlaces(countryId) } returns ApiResult.Empty

        val status = repository.getPlaces(countryId)

        assertEquals(ExternalCallStatus.Success(emptyList<Nothing>()), status)
    }

    // the card reads top down - the country, then the state, then the city - and the API promises
    // no order of its own
    @Test
    fun `where a media item was taken comes back broadest first`() = runTest {
        val mediaId = Uuid.random()

        coEvery { api.getMediaPlaces(mediaId) } returns ApiResult.Success(
            listOf(
                place(name = "Boston", kind = "city"),
                place(name = "United States", kind = "country"),
                place(name = "Massachusetts", kind = "state"),
            ),
        )

        val status = repository.getMediaPlaces(mediaId)

        assertEquals(
            listOf("United States", "Massachusetts", "Boston"),
            (status as ExternalCallStatus.Success).result.map { it.name },
        )
    }

    // a media item nobody geocoded is an ordinary answer, and asking twice for it is wasted
    @Test
    fun `a media item with nowhere to show is answered once and remembered`() = runTest {
        val mediaId = Uuid.random()

        coEvery { api.getMediaPlaces(mediaId) } returns ApiResult.Success(emptyList())

        assertEquals(
            ExternalCallStatus.Success(emptyList<Nothing>()),
            repository.getMediaPlaces(mediaId),
        )

        // the second read is served from the cache
        assertEquals(
            ExternalCallStatus.Success(emptyList<Nothing>()),
            repository.getMediaPlaces(mediaId),
        )

        coVerify(exactly = 1) { api.getMediaPlaces(mediaId) }
    }

    private fun place(
        id: Uuid = Uuid.random(),
        name: String,
        kind: String,
    ) = ApiPlace(
        id = id,
        parentId = null,
        kind = kind,
        name = name,
        slug = name.lowercase(),
        mediaCount = 12,
        ancestorNames = emptyList(),
        coverUrl = null,
        coverMediaId = null,
        childCount = 3,
    )
}
