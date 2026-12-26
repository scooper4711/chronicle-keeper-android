package io.github.scooper4711.chroniclekeeper.demiplane

import io.github.scooper4711.chroniclekeeper.record.storage.PortraitError
import io.github.scooper4711.tabletopkit.http.ConnectionError
import io.github.scooper4711.tabletopkit.http.HttpClient
import io.github.scooper4711.tabletopkit.http.HttpRequest
import io.github.scooper4711.tabletopkit.http.HttpResponse
import java.io.IOException
import org.jsoup.Jsoup

/**
 * Reads a character's portrait from their public Demiplane sheet, whose page names it in its `og:image` tag
 * (`DemiplanePortraitSource`). No sign-in is involved. Only Demiplane's sheet pages and portrait storage are asked,
 * and an answer that comes from anywhere else, after a redirect, is not used.
 *
 * `http` must be a client of its own, never paizo.com's. Two requests for each portrait, neither tried again.
 *
 * What goes wrong is said here, as a `PortraitError`: the app's other messages about a failed request name paizo.com.
 */
class DemiplanePortraitSource(private val http: HttpClient) {
    /** The portrait's image data, as Demiplane keeps it. */
    suspend fun imageData(sheet: DemiplaneSheet): ByteArray {
        // A session for this portrait alone: a cookie the page sets is gone with it.
        val session = http.freshSession()
        val page = answer(session, sheet.address, DemiplaneSheet.HOST)
        val image = portraitAddress(page.text)
            ?: throw error("the sheet shows no portrait, or it isn't shared publicly")
        val picture = answer(session, image, IMAGE_HOST).data
        if (picture.size > MAXIMUM_BYTES) throw error("the picture is too large to keep")
        return picture
    }

    private suspend fun answer(session: HttpClient, address: String, host: String): HttpResponse {
        val response = try {
            session.send(HttpRequest(address))
        } catch (failure: IOException) {
            throw error(connectionText(ConnectionError.from(failure)))
        }
        if (httpsUrlOn(host, response.finalURL ?: address) == null) {
            throw error("Demiplane sent the request somewhere else")
        }
        if (response.statusCode !in SUCCESS) throw error("Demiplane answered with HTTP ${response.statusCode}")
        return response
    }

    private fun connectionText(error: ConnectionError): String = when (error.code) {
        ConnectionError.Code.NotConnectedToInternet, ConnectionError.Code.DataNotAllowed,
        ConnectionError.Code.InternationalRoamingOff -> "you are not connected to the internet"
        else -> "Demiplane didn't answer. Check your connection, or try again later"
    }

    private fun error(failure: String) = PortraitError("Reading the Demiplane portrait", failure)

    internal companion object {
        const val IMAGE_HOST = "demiplane-prod-app-avatar.s3.us-west-2.amazonaws.com"

        /** As large as a picked picture may be. The client has read it all by then: this only refuses to decode it. */
        const val MAXIMUM_BYTES = 32 * 1024 * 1024

        private val SUCCESS = 200 until 300

        /** The page's portrait, when it is kept in Demiplane's portrait storage. Their generic artwork isn't. */
        fun portraitAddress(html: String): String? {
            val content = Jsoup.parse(html).selectFirst("meta[property=og:image]")?.attr("content") ?: return null
            return httpsUrlOn(IMAGE_HOST, content)?.newBuilder()?.fragment(null)?.build()?.toString()
        }
    }
}
