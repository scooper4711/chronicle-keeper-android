package io.github.scooper4711.chroniclekeeper.record.catalog

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoverHostTest {
    @Test
    fun paizosAndWarhornsServersAreAllowed() {
        val addresses = listOf(
            "https://paizo.com/image/product/catalog/PZO/sample_500.jpeg",
            "https://cdn.paizo.com/image/product/catalog/PZO/sample.jpeg",
            "https://cdn11.bigcommerce.com/s-e0sdfpgiwh/images/stencil/1280x1280/products/1/512/sample.png?c=1",
            "https://warhorn.imgix.net/sample0123",
            "https://warhorn-production-storage.s3.amazonaws.com/covers/sample.jpg"
        )
        for (address in addresses) {
            assertTrue(CoverHost.isAllowed(address), address)
        }
    }

    @Test
    fun anyOtherServerIsLeftOut() {
        val addresses = listOf(
            "https://i.imgur.com/sample.png",
            "https://help.example.com/hc/cover.png",
            "https://cdn11.bigcommerce.com/s-anotherstore/images/cover.png",
            "https://paizo.com.example.net/cover.png",
            "https://notwarhorn.s3.amazonaws.com/cover.png",
            "http://paizo.com/image/cover.jpeg"
        )
        for (address in addresses) {
            assertFalse(CoverHost.isAllowed(address), address)
        }
    }

    // The tests below are this port's own: the Swift's `URL` does the reading that is done by hand here.

    @Test
    fun anAddressThatIsNotWellFormedIsLeftOut() {
        val addresses = listOf(
            "", "https://", "https:///image.jpg", "paizo.com/image.jpg", "https://paizo.com/a b.jpg",
            "https://paizo.com/a\u0000b.jpg", "https://cdn11.bigcommerce.com", "https://cdn11.bigcommerce.com/",
            "https://cdn11.bigcommerce.com/%73-e0sdfpgiwh/cover.png"
        )
        for (address in addresses) {
            assertFalse(CoverHost.isAllowed(address), address)
        }
    }

    @Test
    fun aHostIsReadInLowerCaseWithoutItsPortOrLogin() {
        assertTrue(CoverHost.isAllowed("https://CDN.Paizo.com:443/image.jpg"))
        assertTrue(CoverHost.isAllowed("https://paizo.com"))
        assertTrue(CoverHost.isAllowed("https://paizo.com?cover=1"))
        // The login in front of the host is not the host.
        assertFalse(CoverHost.isAllowed("https://paizo.com@example.net/image.jpg"))
        assertTrue(CoverHost.isAllowed("https://sample@paizo.com/image.jpg"))
    }
}
