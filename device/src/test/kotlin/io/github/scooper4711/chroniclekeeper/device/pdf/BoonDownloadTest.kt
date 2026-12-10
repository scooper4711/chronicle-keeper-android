package io.github.scooper4711.chroniclekeeper.device.pdf

import io.github.scooper4711.chroniclekeeper.record.demo.DemoBoons
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull

/**
 * The Swift's `BoonDownloadTests.demoBoonsAreRealPDFsExceptTheLockedOne`, waiting for the app's drawing (D4). The
 * drawing needs Android, so here it is a stand-in that makes a PDF's first bytes; `DemoPdfTest` (instrumented) opens
 * the real drawing's file with Android's own renderer.
 */
class BoonDownloadTest {
    private val signature = "%PDF".toByteArray(Charsets.US_ASCII)

    @Test
    fun demoBoonsAreRealPDFsExceptTheLockedOne() = runTest {
        val source = DemoBoons.Source { signature + it.name.toByteArray() }
        val boons = DemoBoons.boons
        val first = requireNotNull(source.pdf(boons[0]))
        assertContentEquals(signature, first.copyOfRange(0, signature.size))
        assertNull(source.pdf(boons[3]))
    }
}
