package io.github.scooper4711.chroniclekeeper.record.catalog

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoverHostTest {
    @Test
    fun allowsPaizosServers() {
        val addresses = listOf(
            "https://paizo.com/image/product/catalog/PZO/sample_500.jpeg",
            "https://cdn.paizo.com/image/product/catalog/PZO/sample.jpeg",
            "https://cdn11.bigcommerce.com/s-e0sdfpgiwh/images/stencil/1280x1280/products/1/512/sample.png?c=1",
            "https://paizo-images.s3-us-west-2.amazonaws.com/a.jpg",
            "https://paizo-images.s3.us-west-2.amazonaws.com/a.jpg",
            "https://paizo.s3-us-west-2.amazonaws.com/a.jpg", "https://PAIZO.s3.us-west-2.amazonaws.com/a.jpg",
            "https://s3-us-west-2.amazonaws.com/paizo-images/covers/a.jpg"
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
            "http://paizo.com/image/cover.jpeg",
            "https://evil.s3.amazonaws.com/a.jpg",
            "https://paizo-images-evil.s3-us-west-2.amazonaws.com/a.jpg",
            "https://paizo.s3.us-east-1.amazonaws.com/a.jpg",
            "https://s3-us-west-2.amazonaws.com/other-bucket/a.jpg",
            "https://s3-us-west-2.amazonaws.com/paizo-images",
            "http://paizo-images.s3-us-west-2.amazonaws.com/a.jpg"
        )
        for (address in addresses) {
            assertFalse(CoverHost.isAllowed(address), address)
        }
    }

    @Test
    fun refusesWarhornHostsSinceWarhornKeepsNoCovers() {
        val addresses = listOf(
            "https://warhorn.imgix.net/a.jpg", "https://warhorn-uploads.s3.amazonaws.com/a.jpg",
            "https://warhorn-prod.s3.us-east-1.amazonaws.com/a.jpg"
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
    fun aHostIsReadInLowerCaseWithoutItsPort() {
        assertTrue(CoverHost.isAllowed("https://CDN.Paizo.com:443/image.jpg"))
        assertTrue(CoverHost.isAllowed("https://paizo.com"))
        assertTrue(CoverHost.isAllowed("https://paizo.com?cover=1"))
        assertTrue(CoverHost.isAllowed("https://paizo.com#cover"))
    }

    @Test
    fun anAddressTwoReadersCouldTakeDifferentlyIsLeftOut() {
        val addresses = listOf(
            // A login in front of the host, whichever side the allowed name is on.
            "https://paizo.com@example.net/image.jpg", "https://sample@paizo.com/image.jpg",
            // A backslash, which a browser's reader takes for a slash.
            "https://example.net\\@paizo.com/image.jpg", "https://paizo.com\\image.jpg",
            // Escapes, other alphabets and number forms in the host.
            "https://paizo%2Ecom/image.jpg", "https://paizo.com%2F.example.net/image.jpg",
            "https://p\u0430izo.com/image.jpg", "https://[::1]/image.jpg", "https://paizo.com:/image.jpg",
            "https://paizo.com:44a/image.jpg", "https://:443/image.jpg"
        )
        for (address in addresses) {
            assertFalse(CoverHost.isAllowed(address), address)
        }
    }

    @Test
    fun aPathThatStepsOutOfPaizosFolderIsLeftOut() {
        val store = "https://cdn11.bigcommerce.com/${CoverHost.PAIZO_STORE}"
        assertTrue(CoverHost.isAllowed("$store/images/cover.v2.png"))
        assertTrue(CoverHost.isAllowed("$store/images/..cover.png"))
        assertTrue(CoverHost.isAllowed("$store/images/..a.b..jpg"))
        // Escaped twice: a server decodes it once, to "%2e%2e", which is a name and no step.
        assertTrue(CoverHost.isAllowed("$store/%252e%252e/cover.png"))
        val addresses = listOf(
            "$store/../s-other/cover.png", "$store/images/../../s-other/cover.png", "$store/%2e%2e/s-other/cover.png",
            "$store/.%2E/s-other/cover.png", "$store/./cover.png", "$store/images/..",
            // An escaped slash or backslash, which a server that decodes first takes for a separator.
            "$store/..%2fs-other/a.jpg", "$store/%2e%2e%2Fs-other/a.jpg", "$store/..%5Cs-other/a.jpg",
            // A byte that decodes to no text changes nothing here, as the path is read as written.
            "$store/..%2fs-other/%FF.jpg"
        )
        for (address in addresses) {
            assertFalse(CoverHost.isAllowed(address), address)
        }
    }

    @Test
    fun aPathThatStepsOutOfPaizosBucketIsLeftOut() {
        val bucket = "https://s3-us-west-2.amazonaws.com/${CoverHost.PAIZO_BUCKET}"
        assertTrue(CoverHost.isAllowed("$bucket/covers/cover.v2.png"))
        val addresses = listOf(
            "$bucket/../other-bucket/a.jpg", "$bucket/%2e%2e/other-bucket/a.jpg", "$bucket/.%2E/other-bucket/a.jpg",
            "$bucket/./a.jpg", "$bucket/covers/.."
        )
        for (address in addresses) {
            assertFalse(CoverHost.isAllowed(address), address)
        }
    }
}
