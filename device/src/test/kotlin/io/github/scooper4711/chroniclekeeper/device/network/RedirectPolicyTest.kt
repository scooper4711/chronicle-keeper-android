package io.github.scooper4711.chroniclekeeper.device.network

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class RedirectPolicyTest {
    private fun get(url: String) = Request.Builder().url(url).build()

    private fun post(url: String) = Request.Builder().url(url)
        .post("zzz=sample".toRequestBody("application/x-www-form-urlencoded".toMediaType())).build()

    private fun next(
        policy: RedirectPolicy,
        request: Request,
        status: Int,
        location: String?
    ): Request? = policy.next(request, request, RedirectAnswer(status, location, request.url))

    @Test
    fun aRedirectFromHttpsToHttpIsNeverFollowed() {
        val request = get("https://alpha.example.org/a")
        for (policy in listOf(RedirectPolicy(allowsCleartext = false), RedirectPolicy(allowsCleartext = true))) {
            assertNull(next(policy, request, 302, "http://alpha.example.org/b"))
        }
    }

    @Test
    fun aRedirectToHttpIsNotFollowedWhereCleartextIsNotAllowed() {
        val request = get("https://alpha.example.org/a")
        assertNull(next(RedirectPolicy(allowsCleartext = false), request, 301, "http://beta.example.org/b"))
    }

    @Test
    fun aRedirectToHttpsIsFollowedAndResolvedAgainstTheAddress() {
        val request = get("https://alpha.example.org/dir/a")
        val followed = next(RedirectPolicy(allowsCleartext = false), request, 302, "b?x=1")
        assertEquals("https://alpha.example.org/dir/b?x=1".toHttpUrl(), followed?.url)
    }

    @Test
    fun aRedirectOfAPostOverHttpsFollowsOnlyTheSameSchemeHostAndPort() {
        val policy = RedirectPolicy(allowsCleartext = false)
        val request = post("https://alpha.example.org/form")
        assertEquals("https://alpha.example.org/next".toHttpUrl(), next(policy, request, 307, "/next")?.url)
        val elsewhere = listOf(
            "https://beta.example.org/x", "https://alpha.example.org:8443/x",
            "https://alpha.example.org.other.example/x",
            "http://alpha.example.org/x", "//beta.example.org/x"
        )
        for (target in elsewhere) assertNull(next(policy, request, 307, target), "target $target")
    }

    @Test
    fun aRedirectThatIsNotOneIsNotFollowed() {
        val policy = RedirectPolicy(allowsCleartext = false)
        val request = get("https://alpha.example.org/a")
        assertNull(next(policy, request, 200, "/b"))
        assertNull(next(policy, request, 304, "/b"))
        assertNull(next(policy, request, 302, null))
        assertNull(next(policy, request, 302, "http://"))
    }

    @Test
    fun aPostBecomesABodylessGetOnAnythingButA307OrA308() {
        val policy = RedirectPolicy(allowsCleartext = false)
        val request = post("https://alpha.example.org/form")
        for (status in listOf(300, 301, 302, 303)) {
            val followed = next(policy, request, status, "/next")
            assertEquals("GET", followed?.method, "status $status")
            assertNull(followed?.body)
        }
        for (status in listOf(307, 308)) {
            assertEquals("POST", next(policy, request, status, "/next")?.method, "status $status")
        }
    }
}
