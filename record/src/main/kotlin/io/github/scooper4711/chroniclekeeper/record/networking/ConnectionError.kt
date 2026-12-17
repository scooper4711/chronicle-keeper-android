package io.github.scooper4711.chroniclekeeper.record.networking

import java.io.EOFException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.MalformedURLException
import java.net.NoRouteToHostException
import java.net.ProtocolException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * A request that got no answer: the plain-Kotlin stand-in for the `URLError` the Swift's failure messages look at.
 * The real client throws this, made with `from` out of what its library threw, so a failure message never shows
 * the library's own text, which can hold the address.
 *
 * The message is a fixed text for each code. The library's exception is not kept as the cause either: a logged stack
 * trace would print its message.
 */
class ConnectionError(val code: Code) : IOException(code.description) {
    /** The `URLError` codes the Swift tells apart, and a few it shows as they are. */
    enum class Code(val description: String) {
        NotConnectedToInternet("The internet connection appears to be offline."),
        NetworkConnectionLost("The network connection was lost."),
        DataNotAllowed("Mobile data is turned off for this app."),
        InternationalRoamingOff("International roaming is turned off."),
        TimedOut("The request timed out."),
        CannotFindHost("A server with the specified host name could not be found."),
        CannotConnectToHost("Could not connect to the server."),
        DnsLookupFailed("The name of the server could not be looked up."),
        BadUrl("The address is not one the app can open."),
        SecureConnectionFailed("A secure connection to the server could not be made."),
        BadServerResponse("The server sent an answer the app could not read."),
        Other("The request failed.")
    }

    override fun equals(other: Any?): Boolean = other is ConnectionError && other.code == code

    override fun hashCode(): Int = code.hashCode()

    override fun toString(): String = "ConnectionError($code)"

    companion object {
        /**
         * The code for what a Java or OkHttp request threw. Android says "no such host" when it is offline: the real
         * client asks the system whether there is a network and gives `NotConnectedToInternet` itself when there is
         * none, since only it can know.
         */
        fun from(failure: IOException): ConnectionError = failure as? ConnectionError
            ?: ConnectionError(codeOf(failure))

        private fun codeOf(failure: IOException): Code = when (failure) {
            is UnknownHostException -> Code.CannotFindHost
            is SocketTimeoutException -> Code.TimedOut
            is ConnectException, is NoRouteToHostException -> Code.CannotConnectToHost
            is SSLException -> Code.SecureConnectionFailed
            is MalformedURLException -> Code.BadUrl
            // OkHttp's answer to a status line or headers that aren't HTTP: the Swift's `.badServerResponse`.
            is ProtocolException -> Code.BadServerResponse
            is SocketException, is EOFException -> Code.NetworkConnectionLost
            // OkHttp's call timeout is an InterruptedIOException that says "timeout".
            is InterruptedIOException -> Code.TimedOut
            else -> Code.Other
        }
    }
}
