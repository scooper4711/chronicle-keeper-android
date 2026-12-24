package io.github.scooper4711.chroniclekeeper.device.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Keeps OkHttp from sending a request again by itself after a 503 that says to retry at once: it does so even with
 * `retryOnConnectionFailure(false)`, which covers a dropped connection and a 408.
 */
internal object NoRetryAfter : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response =
        chain.proceed(chain.request()).newBuilder().removeHeader("Retry-After").build()
}
