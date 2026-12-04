package us.mikeandwan.photos.domain

import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Runs [func] every [intervalMillis] while started, on the [scope] of whoever owns it - so it ends with
 * that owner rather than on a scope of its own that nothing else could reach.
 */
class PeriodicJob(
    scope: CoroutineScope,
    doJob: Boolean = false,
    intervalMillis: Long = 3000,
    private val func: suspend () -> Unit,
) {
    private var job: Job? = null
    private val _doJob = MutableStateFlow(doJob)
    private val _intervalMillis = MutableStateFlow(intervalMillis)

    val isRunning = _doJob.asStateFlow()

    fun start() {
        _doJob.update { true }
    }

    fun stop() {
        _doJob.update { false }
    }

    /** Stops the job for good, ahead of its owner's scope going if the owner needs it sooner. */
    fun cancel() {
        stop()
        loop.cancel()
    }

    fun setIntervalMillis(millis: Long) {
        _intervalMillis.update { millis }
    }

    private val loop =
        scope.launch {
            combine(_doJob, _intervalMillis) { run, interval -> run to interval }
                .distinctUntilChanged()
                .collect { (run, interval) ->
                    job?.cancel()
                    if (run) {
                        job = launch {
                            while (isActive) {
                                delay(interval.milliseconds)
                                func()
                            }
                        }
                    }
                }
        }
}
