package io.github.scooper4711.chroniclekeeper.device.network

import io.github.scooper4711.tabletopkit.http.ConnectionError
import io.github.scooper4711.tabletopkit.http.FormField
import io.github.scooper4711.tabletopkit.http.HttpRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.runBlocking

class DemiplaneClientTest {
    @Test
    fun userAgentNamesTheAppItsVersionAndItsProjectAndNoBrowser() {
        assertEquals(
            "ChronicleKeeperAndroid/1.4.2 (Tableside Toolkit; +https://www.tablesidetoolkit.com)",
            DemiplaneClient.userAgent("1.4.2")
        )
    }

    /** Refused before anything is sent, so this asks no one. */
    @Test
    fun aFormIsNeverSent() {
        val form = HttpRequest.postForm("https://app.demiplane.com/", listOf(FormField("name", "value")))
        val refused = assertFailsWith<ConnectionError> {
            runBlocking { DemiplaneClient.make("1.4.2") { true }.send(form) }
        }
        assertEquals(ConnectionError.Code.BadUrl, refused.code)
    }
}
