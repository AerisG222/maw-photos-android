package us.mikeandwan.photos.data.repository

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import timber.log.Timber
import us.mikeandwan.photos.data.database.DeveloperLog
import us.mikeandwan.photos.data.database.DeveloperLogDao
import us.mikeandwan.photos.di.IoDispatcher

@Singleton
class ErrorRepository
    @Inject
    constructor(
        private val developerLogDao: DeveloperLogDao,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) {
        // a message is something that happened, not a state the app is in, so it is an event rather
        // than a value: a state flow would swallow the same message raised twice in a row - it
        // compares equal to what it already holds - and hand the last one to every new collector, so
        // an error from before a rotation would be shown again after it.
        //
        // nothing is replayed, so a message raised while nobody is collecting - the app in the
        // background, a worker's refresh failing hours before it is next opened - is dropped rather
        // than saved up to be shown out of context later.  the buffer is for the one collector
        // there is, which is still showing the last message when the next arrives.
        private val _errors = MutableSharedFlow<String>(
            extraBufferCapacity = 8,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
        val errors: SharedFlow<String> = _errors.asSharedFlow()

        // the one thing the state flow did get right: a burst of failures that all say the same
        // thing - the background refresh walking year after year while offline, a grid and the
        // pager's detail cards failing together - is one message, not a queue of identical
        // snackbars playing one after another.  so the message last shown is not shown again until
        // this long after it was, which also lets a failure that keeps happening say so now and
        // then rather than only once.
        private val repeatWindow = 10.seconds
        private val lock = Any()
        private var lastShown: Pair<String, ComparableTimeMark>? = null

        // the clock the window is measured against, swapped for a test one in tests
        internal var timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic

        private val _isDeveloperMode = MutableStateFlow(false)
        val isDeveloperMode = _isDeveloperMode.asStateFlow()

        val developerLogs = developerLogDao.getRecentLogs()

        fun showError(message: String) {
            // raised from whichever thread a failing call finished on
            val isRepeat = synchronized(lock) {
                val now = timeSource.markNow()
                val last = lastShown

                if (last != null && last.first == message && now - last.second < repeatWindow) {
                    true
                } else {
                    lastShown = message to now
                    false
                }
            }

            if (!isRepeat) {
                _errors.tryEmit(message)
            }
        }

        fun toggleDeveloperMode(code: String): Boolean {
            if (code == "mawsome") {
                _isDeveloperMode.update { !it }
                return true
            }
            return false
        }

        suspend fun logError(
            message: String,
            throwable: Throwable? = null,
        ) {
            Timber.e(throwable, message)
            withContext(ioDispatcher) {
                try {
                    developerLogDao.insert(
                        DeveloperLog(
                            message = message,
                            timestamp = Clock.System.now(),
                            level = "ERROR",
                            throwable = throwable?.stackTraceToString(),
                        ),
                    )
                    developerLogDao.pruneOldLogs()
                } catch (e: CancellationException) {
                    // a cancelled caller has to stop, not carry on as though this had merely failed
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to write error log to database")
                }
            }
        }

        suspend fun logInfo(message: String) {
            Timber.i(message)
            withContext(ioDispatcher) {
                try {
                    developerLogDao.insert(
                        DeveloperLog(
                            message = message,
                            timestamp = Clock.System.now(),
                            level = "INFO",
                        ),
                    )
                    developerLogDao.pruneOldLogs()
                } catch (e: CancellationException) {
                    // a cancelled caller has to stop, not carry on as though this had merely failed
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Failed to write info log to database")
                }
            }
        }

        suspend fun clearLogs() {
            withContext(ioDispatcher) {
                developerLogDao.clearAll()
            }
        }
    }
