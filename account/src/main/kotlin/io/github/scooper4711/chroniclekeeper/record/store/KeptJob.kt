package io.github.scooper4711.chroniclekeeper.record.store

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Starts work the Swift keeps as a `Task` in a property (the cover pass, the boon run, the reward reading). The job
 * is handed to `keep` before any of its work runs, whatever the dispatcher.
 *
 * A plain `launch` on a dispatcher that runs a new coroutine at once (`Dispatchers.Main.immediate`, which a view
 * model's scope uses) runs the work up to its first wait before it returns the job. Work that never waits, such as
 * a pass that finds everything in a table, would then end and clear its property before the caller had set it, and
 * the finished job would stay there as if it were still running: no pass would start again.
 */
internal fun CoroutineScope.launchKept(keep: (Job) -> Unit, work: suspend CoroutineScope.() -> Unit) {
    val job = launch(start = CoroutineStart.LAZY, block = work)
    keep(job)
    job.start()
}
