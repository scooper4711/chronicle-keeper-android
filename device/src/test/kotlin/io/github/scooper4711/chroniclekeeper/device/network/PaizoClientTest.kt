package io.github.scooper4711.chroniclekeeper.device.network

import kotlin.test.Test
import kotlin.test.assertEquals

/** The client's name for itself; what it does with a request is tested in the kit. */
class PaizoClientTest {
    /** Letter for letter what the releases before the kit's client sent. */
    @Test
    fun userAgentNamesTheAppItsVersionAndItsProjectAfterSafari() {
        assertEquals(
            "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/160.0.0.0 " +
                "Mobile Safari/537.36 ChronicleKeeperAndroid/1.4.2 " +
                "(Tableside Toolkit; +https://www.tablesidetoolkit.com)",
            PaizoClient.userAgent("1.4.2")
        )
    }
}
