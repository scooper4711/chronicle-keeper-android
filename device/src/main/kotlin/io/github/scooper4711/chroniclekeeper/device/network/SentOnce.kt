package io.github.scooper4711.chroniclekeeper.device.network

import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.RequestBody
import okhttp3.Response
import okio.BufferedSink

/**
 * A body OkHttp sends once for each call. By itself it sends a request again when a kept connection closes without an
 * answer, and after a 408: a form with a password would go out more often than the app knows, and a row of refused
 * sign-ins could lock the account. Whether to try again is the app's to say.
 */
internal class SentOnceBody(private val bytes: ByteArray, private val type: MediaType?) : RequestBody() {
    override fun contentType(): MediaType? = type

    override fun contentLength(): Long = bytes.size.toLong()

    override fun isOneShot(): Boolean = true

    override fun writeTo(sink: BufferedSink) {
        sink.write(bytes)
    }
}

/** Keeps OkHttp from sending a body again after a 503 that says to retry at once, for which it doesn't ask the body. */
internal object NoRetryAfterABody : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val answer = chain.proceed(chain.request())
        if (chain.request().body == null) return answer
        return answer.newBuilder().removeHeader("Retry-After").build()
    }
}
