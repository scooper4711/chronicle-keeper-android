package io.github.scooper4711.chroniclekeeper.demiplane

import io.github.scooper4711.chroniclekeeper.record.storage.PortraitError
import io.github.scooper4711.tabletopkit.http.ConnectionError
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.HttpResponse
import io.github.scooper4711.tabletopkit.http.StubHttpClient
import io.github.scooper4711.tabletopkit.http.html
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

class DemiplanePortraitSourceTest {
    private val stub = StubHttpClient()

    private fun page(image: String) = html("<html><head><meta property=\"og:image\" content=\"$image\"/></head></html>")

    private suspend fun read(): ByteArray =
        DemiplanePortraitSource(stub).imageData(assertNotNull(DemiplaneSheet.of("$SHEET?tab=feats")))

    private suspend fun failure(): String? = assertFailsWith<PortraitError> { read() }.message

    @Test
    fun readsThePortraitThePageNames() = runTest {
        stub.on("character-sheet") { page(IMAGE) }
        stub.on("portrait.png") { HttpResponse(byteArrayOf(1, 2, 3)) }
        assertContentEquals(byteArrayOf(1, 2, 3), read())
        assertEquals(listOf(SHEET, IMAGE), stub.sentRequests.map { it.url })
        assertEquals(setOf(HttpMethod.Get), stub.sentRequests.map { it.method }.toSet())
        assertEquals(emptyMap(), stub.sentRequests.flatMap { it.headers.entries }.associate { it.key to it.value })
    }

    @Test
    fun eachPortraitIsReadInASessionOfItsOwn() = runTest {
        val fresh = StubHttpClient()
        stub.fresh = fresh
        fresh.on("character-sheet") { page(IMAGE) }
        fresh.on("portrait.png") { HttpResponse(byteArrayOf(1)) }
        read()
        assertEquals(0, stub.sentRequests.size)
        assertEquals(2, fresh.sentRequests.size)
    }

    @Test
    fun artworkKeptElsewhereIsNotFetched() = runTest {
        stub.on("character-sheet") { page("https://example.com/generic.png") }
        assertEquals("$READING failed: the sheet shows no portrait, or it isn't shared publicly", failure())
        assertEquals(1, stub.sentRequests.size)
    }

    @Test
    fun onlyAnAddressInThePortraitStorageIsAPortrait() {
        val host = DemiplanePortraitSource.IMAGE_HOST
        val others = listOf(
            "", "portrait.png", "//$host/portrait.png", "http://$host/portrait.png", "https://$host:8443/portrait.png",
            "https://$host.example.org/portrait.png", "https://$host@example.org/portrait.png",
            "https://player@$host/portrait.png", "https://example.org\\@$host/portrait.png",
            "https://other.s3.us-west-2.amazonaws.com/portrait.png"
        )
        for (address in others) assertNull(DemiplanePortraitSource.portraitAddress(page(address).text), address)
        assertNull(DemiplanePortraitSource.portraitAddress("<html></html>"))
        val shouted = IMAGE.replace("https://demiplane", "HTTPS://DEMIPLANE") + "?v=2#top"
        assertEquals("$IMAGE?v=2", DemiplanePortraitSource.portraitAddress(page(shouted).text))
    }

    @Test
    fun aRedirectAwayFromThePortraitStorageFails() = runTest {
        stub.on("character-sheet") { page(IMAGE) }
        stub.on("portrait.png") { HttpResponse(byteArrayOf(1), finalURL = "https://example.com/portrait.png") }
        assertEquals("$READING failed: Demiplane sent the request somewhere else", failure())
    }

    @Test
    fun aRedirectAwayFromTheSheetFailsAndAsksForNoPicture() = runTest {
        stub.on("character-sheet") {
            HttpResponse(page(IMAGE).data, finalURL = "https://app.demiplane.com.example.org/sheet")
        }
        assertEquals("$READING failed: Demiplane sent the request somewhere else", failure())
        assertEquals(1, stub.sentRequests.size)
    }

    @Test
    fun aRefusedRequestNamesDemiplaneAndIsNotTriedAgain() = runTest {
        stub.on("character-sheet") { HttpResponse(ByteArray(0), statusCode = 403) }
        assertEquals("$READING failed: Demiplane answered with HTTP 403", failure())
        assertEquals(1, stub.sentRequests.size)
    }

    @Test
    fun aFailedConnectionNamesDemiplaneOrTheMissingNetwork() = runTest {
        stub.on("character-sheet") { throw ConnectionError(ConnectionError.Code.TimedOut) }
        assertEquals(
            "$READING failed: Demiplane didn't answer. Check your connection, or try again later", failure()
        )
        stub.on("character-sheet") { throw ConnectionError(ConnectionError.Code.NotConnectedToInternet) }
        assertEquals("$READING failed: you are not connected to the internet", failure())
        assertEquals(2, stub.sentRequests.size)
    }

    @Test
    fun aPictureLargerThanAPickedOneMayBeIsRefused() = runTest {
        stub.on("character-sheet") { page(IMAGE) }
        stub.on("portrait.png") { HttpResponse(ByteArray(DemiplanePortraitSource.MAXIMUM_BYTES + 1)) }
        assertEquals("$READING failed: the picture is too large to keep", failure())
    }

    private companion object {
        const val READING = "Reading the Demiplane portrait"
        const val SHEET =
            "https://app.demiplane.com/nexus/pathfinder2e/character-sheet/00000000-1111-4222-8333-444444444444"
        const val IMAGE = "https://${DemiplanePortraitSource.IMAGE_HOST}/portrait.png"
    }
}
