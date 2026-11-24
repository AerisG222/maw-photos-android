package us.mikeandwan.photos.domain.services

import android.webkit.MimeTypeMap
import dagger.hilt.android.ViewModelLifecycle
import dagger.hilt.android.lifecycle.RetainedLifecycle
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonElement
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import us.mikeandwan.photos.authorization.AuthService
import us.mikeandwan.photos.authorization.ScopeAccess
import us.mikeandwan.photos.domain.CategoryRepository
import us.mikeandwan.photos.domain.ErrorRepository
import us.mikeandwan.photos.domain.FileStorageRepository
import us.mikeandwan.photos.domain.MediaFaceRepository
import us.mikeandwan.photos.domain.MediaFeedRepository
import us.mikeandwan.photos.domain.MediaPreferenceRepository
import us.mikeandwan.photos.domain.PeopleRepository
import us.mikeandwan.photos.domain.PlaceRepository
import us.mikeandwan.photos.domain.RandomMediaRepository
import us.mikeandwan.photos.domain.models.Comment
import us.mikeandwan.photos.domain.models.DetectedFace
import us.mikeandwan.photos.domain.models.ExternalCallStatus
import us.mikeandwan.photos.domain.models.Media
import us.mikeandwan.photos.domain.models.MediaPreference
import us.mikeandwan.photos.domain.models.MediaType
import us.mikeandwan.photos.domain.models.Place
import us.mikeandwan.photos.domain.models.PlaceKind

@OptIn(ExperimentalCoroutinesApi::class)
class MediaListServiceTest {

    private val mediaPreference = MutableStateFlow(MediaPreference())
    private val faceRecognitionAccess = MutableStateFlow(ScopeAccess.Granted)

    private lateinit var categoryRepository: CategoryRepository
    private lateinit var randomMediaRepository: RandomMediaRepository
    private lateinit var mediaFeedRepository: MediaFeedRepository
    private lateinit var fileRepository: FileStorageRepository
    private lateinit var mediaFavoriteService: MediaFavoriteService
    private lateinit var mediaCommentService: MediaCommentService
    private lateinit var mediaExifService: MediaExifService
    private lateinit var mediaFaceRepository: MediaFaceRepository
    private lateinit var peopleRepository: PeopleRepository
    private lateinit var mediaFaceService: MediaFaceService
    private lateinit var placeRepository: PlaceRepository
    private lateinit var mediaPlaceService: MediaPlaceService
    private lateinit var mediaPreferenceRepository: MediaPreferenceRepository
    private lateinit var errorRepository: ErrorRepository
    private lateinit var authService: AuthService
    private lateinit var service: MediaListService
    private val viewModelLifecycle = FakeViewModelLifecycle()

    @Before
    fun setUp() {
        // the service does its work on the main dispatcher, and unconfined keeps that work in step
        // with the test rather than needing every assertion to advance a scheduler first
        Dispatchers.setMain(UnconfinedTestDispatcher())

        // FileStorageRepository reads the mime type map while its class initialises, which is a
        // real android call rather than an instance the mock can stand in for
        mockkStatic(MimeTypeMap::class)
        every { MimeTypeMap.getSingleton() } returns mockk(relaxed = true)

        categoryRepository = mockk(relaxed = true)
        randomMediaRepository = mockk(relaxed = true)
        mediaFeedRepository = mockk(relaxed = true)
        fileRepository = mockk()
        mediaFavoriteService = mockk(relaxed = true)
        mediaCommentService = mockk(relaxed = true)
        mediaExifService = mockk(relaxed = true)
        mediaFaceRepository = mockk(relaxed = true)
        peopleRepository = mockk(relaxed = true)

        every { peopleRepository.people } returns MutableStateFlow(emptyList())

        mediaFaceService = MediaFaceService(mediaFaceRepository, peopleRepository)
        placeRepository = mockk(relaxed = true)
        mediaPlaceService = MediaPlaceService(placeRepository)
        mediaPreferenceRepository = mockk(relaxed = true)
        errorRepository = mockk(relaxed = true)
        authService = mockk(relaxed = true)

        every { authService.faceRecognitionAccess } returns faceRecognitionAccess

        // relaxed mocks hand back flows that never emit, and the state here is a combine - one
        // silent source is enough to keep it at its initial value forever
        every { mediaExifService.exif } returns MutableStateFlow<JsonElement?>(null)
        every { mediaCommentService.comments } returns MutableStateFlow<List<Comment>>(emptyList())
        every { mediaPreferenceRepository.getMediaPreference() } returns mediaPreference

        service = MediaListService(
            categoryRepository,
            randomMediaRepository,
            mediaFeedRepository,
            fileRepository,
            mediaFavoriteService,
            mediaCommentService,
            mediaExifService,
            mediaFaceService,
            mediaPlaceService,
            mediaPreferenceRepository,
            errorRepository,
            authService,
            viewModelLifecycle,
        )
    }

    @Test
    fun `initialize updates state with source media`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        val mediaList = listOf(
            Media(id = mediaId, categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false)
        )
        val sourceMedia = MutableStateFlow(mediaList)
        val duration = MutableStateFlow(5000L)

        // Act
        service.initialize(sourceMedia, duration)

        // Assert
        assertEquals(mediaList, service.state.value.media)
    }

    @Test
    fun `SetActiveId action updates activeId in state`() = runTest {
        // Arrange
        val mediaId = Uuid.random()

        // Act
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Assert
        assertEquals(mediaId, service.state.value.activeId)
    }

    @Test
    fun `ToggleShowDetails action toggles showDetailSheet`() = runTest {
        // Arrange
        assertFalse(service.state.value.showDetailSheet)

        // Act
        service.onAction(MediaListAction.ToggleShowDetails)

        // Assert
        assertTrue(service.state.value.showDetailSheet)

        // Act
        service.onAction(MediaListAction.ToggleShowDetails)

        // Assert
        assertFalse(service.state.value.showDetailSheet)
    }

    @Test
    fun `zooming in pauses the slideshow and zooming out resumes it`() = runTest {
        // Arrange
        service.onAction(MediaListAction.ToggleSlideshow)
        assertTrue(service.state.value.isSlideshowPlaying)

        // Act
        service.onAction(MediaListAction.SetIsZoomed(true))

        // Assert
        assertFalse(service.state.value.isSlideshowPlaying)

        // Act
        service.onAction(MediaListAction.SetIsZoomed(false))

        // Assert
        assertTrue(service.state.value.isSlideshowPlaying)
    }

    @Test
    fun `zooming out does not start a slideshow that was not running`() = runTest {
        // Act
        service.onAction(MediaListAction.SetIsZoomed(true))
        service.onAction(MediaListAction.SetIsZoomed(false))

        // Assert
        assertFalse(service.state.value.isSlideshowPlaying)
    }

    @Test
    fun `closing the details while still zoomed leaves the slideshow paused`() = runTest {
        // Arrange
        service.onAction(MediaListAction.ToggleSlideshow)
        service.onAction(MediaListAction.SetIsZoomed(true))
        service.onAction(MediaListAction.ToggleShowDetails)

        // Act
        service.onAction(MediaListAction.ToggleShowDetails)

        // Assert
        assertFalse(service.state.value.isSlideshowPlaying)

        // Act
        service.onAction(MediaListAction.SetIsZoomed(false))

        // Assert
        assertTrue(service.state.value.isSlideshowPlaying)
    }

    @Test
    fun `zooming out with the details still open leaves the slideshow paused`() = runTest {
        // Arrange
        service.onAction(MediaListAction.ToggleSlideshow)
        service.onAction(MediaListAction.ToggleShowDetails)
        service.onAction(MediaListAction.SetIsZoomed(true))

        // Act
        service.onAction(MediaListAction.SetIsZoomed(false))

        // Assert
        assertFalse(service.state.value.isSlideshowPlaying)

        // Act
        service.onAction(MediaListAction.ToggleShowDetails)

        // Assert
        assertTrue(service.state.value.isSlideshowPlaying)
    }

    @Test
    fun `stopping the slideshow while zoomed is not undone by zooming out`() = runTest {
        // Arrange - paused by the zoom, then started and stopped again by hand
        service.onAction(MediaListAction.ToggleSlideshow)
        service.onAction(MediaListAction.SetIsZoomed(true))
        service.onAction(MediaListAction.ToggleSlideshow)
        service.onAction(MediaListAction.ToggleSlideshow)

        // Act
        service.onAction(MediaListAction.SetIsZoomed(false))

        // Assert
        assertFalse(service.state.value.isSlideshowPlaying)
    }

    @Test
    fun `a slideshow reaching the end waits for a page still on its way`() = runTest {
        // Arrange
        val first = Media(id = Uuid.random(), categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false)
        val second = Media(id = Uuid.random(), categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false)
        val source = MutableStateFlow(listOf(first))
        val isLoadingMore = MutableStateFlow(true)

        service.initialize(source, MutableStateFlow(10L), isLoadingMore)
        service.onAction(MediaListAction.SetActiveId(first.id))

        // Act
        service.onAction(MediaListAction.ToggleSlideshow)
        withContext(Dispatchers.Default) { delay(100.milliseconds) }

        // Assert - still going, and still on the last photo it has
        assertTrue(service.state.value.isSlideshowPlaying)
        assertEquals(first.id, service.state.value.activeId)

        // Act
        source.value = listOf(first, second)
        isLoadingMore.value = false

        // Assert
        awaitState { it.activeId == second.id }
    }

    @Test
    fun `a slideshow stops at the end when nothing more is on its way`() = runTest {
        // Arrange
        val only = Media(id = Uuid.random(), categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false)

        service.initialize(MutableStateFlow(listOf(only)), MutableStateFlow(10L))
        service.onAction(MediaListAction.SetActiveId(only.id))

        // Act
        service.onAction(MediaListAction.ToggleSlideshow)

        // Assert
        awaitState { !it.isSlideshowPlaying }
    }

    // the slideshow runs on its own dispatcher in real time, out of reach of the test scheduler
    private suspend fun awaitState(predicate: (MediaListState) -> Boolean) {
        withContext(Dispatchers.Default) {
            withTimeout(5.seconds) {
                while (!predicate(service.state.value)) {
                    delay(10.milliseconds)
                }
            }
        }
    }

    @Test
    fun `Reset action clears state`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        service.onAction(MediaListAction.SetActiveId(mediaId))
        service.onAction(MediaListAction.ToggleShowDetails)

        // Act
        service.onAction(MediaListAction.Reset)

        // Assert
        assertEquals(Uuid.NIL, service.state.value.activeId)
        assertFalse(service.state.value.showDetailSheet)
    }

    // leaving the pager resets it, and the same view model is reused for the next visit - so the
    // list has to survive that reset.  the feed it mirrors only re-emits when it changes, and it
    // has not, which would leave the second visit with nothing to show but a spinner.
    @Test
    fun `the media survives a reset so a second visit to the pager still has it`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        val mediaList = listOf(
            Media(id = mediaId, categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false),
        )

        service.initialize(MutableStateFlow(mediaList), MutableStateFlow(5000L))
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Act - the pager is left, and then opened again over the same feed
        service.onAction(MediaListAction.Reset)
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Assert
        assertEquals(mediaList, service.state.value.media)
        assertEquals(mediaId, service.state.value.activeId)
        assertEquals(mediaList.first(), service.state.value.activeMedia)
    }

    @Test
    fun `SaveFileToShare action calls repository and triggers callback`() = runTest {
        // Arrange
        val url = "https://photos.example/test.avif"
        val expectedFile = mockk<File>()
        var capturedFile: File? = null

        coEvery { fileRepository.saveMediaToShare(url) } returns expectedFile

        // Act
        service.onAction(
            MediaListAction.SaveFileToShare(url) {
                capturedFile = it
            },
        )

        // Assert
        coVerify { fileRepository.saveMediaToShare(url) }
        assertEquals(expectedFile, capturedFile)
    }

    @Test
    fun `SaveFileToShare reports a failure instead of sharing`() = runTest {
        // Arrange
        val url = "https://photos.example/test.avif"
        var callbackInvoked = false

        coEvery { fileRepository.saveMediaToShare(url) } throws IOException("offline")

        // Act
        service.onAction(
            MediaListAction.SaveFileToShare(url) {
                callbackInvoked = true
            },
        )

        // Assert
        assertFalse(callbackInvoked)
        verify { errorRepository.showError(any()) }
    }

    @Test
    fun `faces are fetched for the active photo while highlighting is on`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        val face = DetectedFace(Uuid.random(), Uuid.random(), 0.1f, 0.1f, 0.2f, 0.2f)
        val media = Media(id = mediaId, categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false)

        mediaPreference.value = MediaPreference(showFaceHighlights = true)
        every { mediaFaceRepository.getFaces(mediaId) } returns
            flowOf(ExternalCallStatus.Success(listOf(face)))

        service.initialize(MutableStateFlow(listOf(media)), MutableStateFlow(5000L))

        // Act
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Assert
        assertEquals(listOf(face.id), service.state.value.facesToHighlight.map { it.id })
    }

    @Test
    fun `faces are not asked for while highlighting is off`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        val media = Media(id = mediaId, categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false)

        mediaPreference.value = MediaPreference(showFaceHighlights = false)

        service.initialize(MutableStateFlow(listOf(media)), MutableStateFlow(5000L))

        // Act
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Assert
        verify(exactly = 0) { mediaFaceRepository.getFaces(any()) }
        assertTrue(service.state.value.facesToHighlight.isEmpty())
    }

    // a box fixed to a frame would be wrong the moment the video moved, so a video is skipped
    // rather than asked about
    @Test
    fun `faces are not asked for on a video`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        val media = Media(id = mediaId, categoryId = Uuid.random(), type = MediaType.Video, isFavorite = false)

        mediaPreference.value = MediaPreference(showFaceHighlights = true)

        service.initialize(MutableStateFlow(listOf(media)), MutableStateFlow(5000L))

        // Act
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Assert
        verify(exactly = 0) { mediaFaceRepository.getFaces(any()) }
        assertTrue(service.state.value.facesToHighlight.isEmpty())
    }

    @Test
    fun `switching highlighting off drops the faces already drawn`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        val faces = listOf(DetectedFace(Uuid.random(), null, 0.1f, 0.1f, 0.2f, 0.2f))
        val media = Media(id = mediaId, categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false)

        mediaPreference.value = MediaPreference(showFaceHighlights = true)
        every { mediaFaceRepository.getFaces(mediaId) } returns flowOf(ExternalCallStatus.Success(faces))

        service.initialize(MutableStateFlow(listOf(media)), MutableStateFlow(5000L))
        service.onAction(MediaListAction.SetActiveId(mediaId))
        assertTrue(service.state.value.facesToHighlight.isNotEmpty())

        // Act
        mediaPreference.value = MediaPreference(showFaceHighlights = false)

        // Assert
        assertTrue(service.state.value.facesToHighlight.isEmpty())
    }

    // the Who card reads the same faces the overlay draws, so hiding the boxes must not throw
    // away the answer the card is showing
    @Test
    fun `switching highlighting off keeps who is in the photo`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        val faces = listOf(DetectedFace(Uuid.random(), null, 0.1f, 0.1f, 0.2f, 0.2f))
        val media = Media(id = mediaId, categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false)

        mediaPreference.value = MediaPreference(showFaceHighlights = true)
        every { mediaFaceRepository.getFaces(mediaId) } returns flowOf(ExternalCallStatus.Success(faces))

        service.initialize(MutableStateFlow(listOf(media)), MutableStateFlow(5000L))
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Act
        mediaPreference.value = MediaPreference(showFaceHighlights = false)

        // Assert
        assertEquals(1, service.state.value.mediaFaces?.unnamedCount)
    }

    // the card is worth reading whether or not somebody wants boxes drawn over their photographs
    @Test
    fun `FetchFaces asks for the faces even while highlighting is off`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        val faces = listOf(DetectedFace(Uuid.random(), null, 0.1f, 0.1f, 0.2f, 0.2f))
        val media = Media(id = mediaId, categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false)

        mediaPreference.value = MediaPreference(showFaceHighlights = false)
        every { mediaFaceRepository.getFaces(mediaId) } returns flowOf(ExternalCallStatus.Success(faces))

        service.initialize(MutableStateFlow(listOf(media)), MutableStateFlow(5000L))
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Act
        service.onAction(MediaListAction.FetchFaces)

        // Assert - known, but still nothing drawn over the photograph
        assertEquals(1, service.state.value.mediaFaces?.unnamedCount)
        assertTrue(service.state.value.facesToHighlight.isEmpty())
    }

    // faces are detected on stills, so a video has nobody to list rather than nobody in it
    @Test
    fun `FetchFaces does nothing for a video`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        val media = Media(id = mediaId, categoryId = Uuid.random(), type = MediaType.Video, isFavorite = false)

        service.initialize(MutableStateFlow(listOf(media)), MutableStateFlow(5000L))
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Act
        service.onAction(MediaListAction.FetchFaces)

        // Assert
        verify(exactly = 0) { mediaFaceRepository.getFaces(any()) }
    }

    @Test
    fun `FetchPlaces asks where the active media was taken`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        val media = Media(id = mediaId, categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false)
        val place = Place(Uuid.random(), null, PlaceKind.Country, "United States", 3, null, 1)

        every { placeRepository.getMediaPlaces(mediaId) } returns
            flowOf(ExternalCallStatus.Success(listOf(place)))

        service.initialize(MutableStateFlow(listOf(media)), MutableStateFlow(5000L))
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // nothing is read for a tab nobody opened
        assertNull(service.state.value.places)

        // Act
        service.onAction(MediaListAction.FetchPlaces)

        // Assert
        assertEquals(listOf(place), service.state.value.places)
    }

    @Test
    fun `ToggleFaceHighlights action writes the preference`() = runTest {
        // Arrange
        mediaPreference.value = MediaPreference(showFaceHighlights = false)

        // Act
        service.onAction(MediaListAction.ToggleFaceHighlights)

        // Assert
        coVerify { mediaPreferenceRepository.setShowFaceHighlights(true) }
    }

    @Test
    fun `ToggleFaceHighlights action turns highlighting back off`() = runTest {
        // Arrange
        mediaPreference.value = MediaPreference(showFaceHighlights = true)

        // Act
        service.onAction(MediaListAction.ToggleFaceHighlights)

        // Assert
        coVerify { mediaPreferenceRepository.setShowFaceHighlights(false) }
    }

    // the pager reads this to decide whether to offer the switch at all
    @Test
    fun `highlighting is unavailable when the api would refuse the calls behind it`() = runTest {
        // Arrange
        faceRecognitionAccess.value = ScopeAccess.Granted
        assertTrue(service.state.value.canHighlightFaces)

        // Act
        faceRecognitionAccess.value = ScopeAccess.Denied

        // Assert
        assertFalse(service.state.value.canHighlightFaces)
    }

    // unknown is "nothing has been read yet" rather than a refusal, so it must not withdraw the
    // switch - see ScopeAccess
    @Test
    fun `highlighting stays on offer while access is still unknown`() = runTest {
        // Act
        faceRecognitionAccess.value = ScopeAccess.Unknown

        // Assert
        assertTrue(service.state.value.canHighlightFaces)
    }

    // the category names the screen and nothing more.  a lookup that fails or never answers used to
    // hold a spinner over media that was fully in hand.
    @Test
    fun `the pager is ready before the category that titles it arrives`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        val mediaList = listOf(
            Media(id = mediaId, categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false),
        )

        every { categoryRepository.getCategory(any()) } returns emptyFlow()

        service.initialize(MutableStateFlow(mediaList), MutableStateFlow(5000L))

        // Act
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Assert
        assertNull(service.state.value.category)
        assertFalse(service.state.value.isLoading)
    }

    // the state changes for reasons that have nothing to do with the item - faces arriving, the
    // detail sheet, a preference - and the category lookup ends in a room flow that never completes,
    // so one lookup per change would pile up collectors that each outlive the screen
    @Test
    fun `the category is looked up once however often the state changes`() = runTest {
        // Arrange
        val categoryId = Uuid.random()
        val mediaId = Uuid.random()
        val mediaList = listOf(
            Media(id = mediaId, categoryId = categoryId, type = MediaType.Photo, isFavorite = false),
        )

        every { categoryRepository.getCategory(categoryId) } returns emptyFlow()

        service.initialize(MutableStateFlow(mediaList), MutableStateFlow(5000L))
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Act - changes that have nothing to do with which item is showing
        service.onAction(MediaListAction.ToggleShowDetails)
        service.onAction(MediaListAction.ToggleShowDetails)
        mediaPreference.value = MediaPreference(showFaceHighlights = true)
        mediaPreference.value = MediaPreference(showFaceHighlights = false)

        // Assert
        verify(exactly = 1) { categoryRepository.getCategory(categoryId) }
    }

    // leaving and coming back has to ask again - the lookup was cancelled on the way out, so
    // remembering it as already requested would leave the screen with no title at all
    @Test
    fun `the category is looked up again after a reset`() = runTest {
        // Arrange
        val categoryId = Uuid.random()
        val mediaId = Uuid.random()
        val mediaList = listOf(
            Media(id = mediaId, categoryId = categoryId, type = MediaType.Photo, isFavorite = false),
        )

        every { categoryRepository.getCategory(categoryId) } returns emptyFlow()

        service.initialize(MutableStateFlow(mediaList), MutableStateFlow(5000L))
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Act
        service.onAction(MediaListAction.Reset)
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Assert
        verify(exactly = 2) { categoryRepository.getCategory(categoryId) }
    }

    // a view model can be reused for a second feed, and wiring one up twice would leave two
    // collectors writing the same state
    @Test
    fun `initializing again points at the new feed rather than both`() = runTest {
        // Arrange
        val first = listOf(
            Media(id = Uuid.random(), categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false),
        )
        val secondId = Uuid.random()
        val second = listOf(
            Media(id = secondId, categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false),
        )
        val firstSource = MutableStateFlow(first)

        service.initialize(firstSource, MutableStateFlow(5000L))

        // Act
        service.initialize(MutableStateFlow(second), MutableStateFlow(5000L))
        firstSource.value = emptyList()

        // Assert - the feed it was re-pointed at, undisturbed by the one it left
        assertEquals(second, service.state.value.media)

        service.onAction(MediaListAction.SetActiveId(secondId))
        assertEquals(secondId, service.state.value.activeId)
    }

    // the flows it collects outlive any one screen, so without this the service - and its state -
    // is held for the rest of the session, once per pager ever opened
    @Test
    fun `clearing the view model stops the service following the feed`() = runTest {
        // Arrange
        val mediaList = listOf(
            Media(id = Uuid.random(), categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false),
        )
        val source = MutableStateFlow(mediaList)

        service.initialize(source, MutableStateFlow(5000L))
        assertEquals(mediaList, service.state.value.media)

        // Act
        viewModelLifecycle.clear()
        source.value = emptyList()

        // Assert - no longer listening
        assertEquals(mediaList, service.state.value.media)
    }

    // credentials that lost the scope would otherwise keep asking for faces the API refuses, once
    // per photo, for a preference the user can no longer see
    @Test
    fun `faces are not asked for when the scope has been withdrawn`() = runTest {
        // Arrange
        val mediaId = Uuid.random()
        val media = Media(id = mediaId, categoryId = Uuid.random(), type = MediaType.Photo, isFavorite = false)

        mediaPreference.value = MediaPreference(showFaceHighlights = true)
        faceRecognitionAccess.value = ScopeAccess.Denied

        service.initialize(MutableStateFlow(listOf(media)), MutableStateFlow(5000L))

        // Act
        service.onAction(MediaListAction.SetActiveId(mediaId))

        // Assert
        verify(exactly = 0) { mediaFaceRepository.getFaces(any()) }
    }

    @After
    fun tearDown() {
        // the service runs on a scope of its own, and its slideshow on another - left open, a tick
        // from one test lands on whichever test is running by then, or on the gap between two
        viewModelLifecycle.clear()
        Dispatchers.resetMain()
        unmockkAll()
    }
}

/** Stands in for the lifecycle Hilt hands a view model scoped object, cleared when the test says. */
private class FakeViewModelLifecycle : ViewModelLifecycle {
    private val listeners = mutableListOf<RetainedLifecycle.OnClearedListener>()

    override fun addOnClearedListener(listener: RetainedLifecycle.OnClearedListener) {
        listeners += listener
    }

    override fun removeOnClearedListener(listener: RetainedLifecycle.OnClearedListener) {
        listeners -= listener
    }

    fun clear() {
        listeners.toList().forEach { it.onCleared() }
        listeners.clear()
    }
}
