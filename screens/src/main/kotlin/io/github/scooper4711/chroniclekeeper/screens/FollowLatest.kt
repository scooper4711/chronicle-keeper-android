package io.github.scooper4711.chroniclekeeper.screens

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest

/**
 * The flow `build` makes of this flow's latest value, starting again each time the value changes; what the flow made
 * of the earlier value is dropped. The browser follows the session's store with it, as the Apple app makes its
 * browser afresh for each store (`.id(store)`). It is `flatMapLatest`, which is still experimental, made of stable
 * parts.
 */
internal fun <A, T> Flow<A>.followLatest(build: (A) -> Flow<T>): Flow<T> =
    channelFlow { collectLatest { value -> build(value).collect { send(it) } } }
