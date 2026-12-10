package io.github.scooper4711.chroniclekeeper.record.store

import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * Runs a store test. The store's jobs run in a scope of their own, a child of the test's, on the test's dispatcher:
 * a job that fails fails the test, and the scope is canceled when the body ends, so a job left waiting (a held
 * search, a gated download) doesn't keep the test from ending. `context` can name another test dispatcher.
 */
fun storeTest(
    context: CoroutineContext = EmptyCoroutineContext,
    body: suspend TestScope.(CoroutineScope) -> Unit
) = runTest(context) {
    val storeScope = CoroutineScope(coroutineContext + Job(coroutineContext.job))
    try {
        body(storeScope)
    } finally {
        storeScope.cancel()
    }
}

/** Something a fake waits for until the test opens it. Everything runs on the test's one thread. */
class Gate {
    private val opened = CompletableDeferred<Unit>()

    suspend fun pass() {
        opened.await()
    }

    fun open() {
        opened.complete(Unit)
    }
}
