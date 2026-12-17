package io.github.scooper4711.chroniclekeeper.device.network

import io.github.scooper4711.chroniclekeeper.record.networking.ConnectionError
import io.github.scooper4711.chroniclekeeper.record.networking.ConnectionError.Code
import io.github.scooper4711.chroniclekeeper.record.networking.HttpRequest
import io.github.scooper4711.chroniclekeeper.record.networking.RetryPolicy
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.time.Duration
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** What the client raises for the failures the retry policy tries again (#156), and the timeout it has (#158). */
class PassingFailureTest {
    /** The Swift's `.badServerResponse`: an answer that isn't HTTP. */
    @Test
    fun anAnswerThatIsNotHttpIsABadServerResponseThatPasses() = runTest {
        ServerSocket(0, 1, InetAddress.getByName("localhost")).use { socket ->
            val listener = thread(isDaemon = true) {
                runCatching { while (true) socket.accept().use(::answerWithoutHttp) }
            }
            val settings = ClientSettings(dns = LocalSites().dns, allowsCleartext = true)
            val client = OkHttpHttpClient("1.0", setOf(LocalSites.ALPHA), { true }, settings)
            val url = "http://${LocalSites.ALPHA}:${socket.localPort}/"
            val failure = assertFailsWith<ConnectionError> { client.send(HttpRequest(url)) }
            assertEquals(ConnectionError(Code.BadServerResponse), failure)
            assertTrue(RetryPolicy.isPassing(failure))
            listener.interrupt()
        }
    }

    /** The Swift's `timeoutIntervalForRequest` went from 60 to 30 seconds; the other timeouts stay. */
    @Test
    fun theServerMaySayNothingForThirtySeconds() {
        val settings = ClientSettings()
        assertEquals(Duration.ofSeconds(30), settings.readTimeout)
        assertEquals(Duration.ofSeconds(20), settings.connectTimeout)
        assertEquals(Duration.ofMinutes(5), settings.callTimeout)
    }

    private fun answerWithoutHttp(connection: Socket) {
        val input = connection.getInputStream()
        val buffer = ByteArray(8192)
        input.read(buffer)
        connection.getOutputStream().apply {
            write("NOT A STATUS LINE\r\n\r\n".toByteArray())
            flush()
        }
    }
}
