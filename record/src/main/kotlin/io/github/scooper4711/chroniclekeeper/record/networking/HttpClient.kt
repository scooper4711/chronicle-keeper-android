package io.github.scooper4711.chroniclekeeper.record.networking

import java.net.URLEncoder

/** The network access the app needs. Tests replace it with a stub; the real one is on OkHttp, in the app. */
interface HttpClient {
    suspend fun send(request: HttpRequest): HttpResponse

    /**
     * Another session with the same settings but cookies of its own, such as for checking a new password without
     * touching the signed-in session. No default, as in the Swift: a wrapper must pass it on (the pacing keeps its one
     * queue), and a default that gave the client itself would check a new password in the signed-in session (#44).
     */
    fun freshSession(): HttpClient

    /** Drops the session's cookies, so the next page that needs a sign-in asks for one. */
    fun forgetSession()
}

/** The two methods paizo.com is asked with. */
enum class HttpMethod(val text: String) {
    Get("GET"),
    Post("POST")
}

/**
 * One request. The address is text with the page's own characters (a boon link may hold raw spaces): the real client
 * encodes it. The address and the body are left out of `toString`, since an address can be bound to the sign-in
 * session and a body can hold the password.
 */
class HttpRequest(
    val url: String,
    val method: HttpMethod = HttpMethod.Get,
    val headers: Map<String, String> = emptyMap(),
    body: ByteArray? = null
) {
    private val bodyBytes = body?.copyOf()

    /** A copy of the body, or null for a request without one. */
    val body: ByteArray?
        get() = bodyBytes?.copyOf()

    /** The header's value, whatever the case of its name, as HTTP has it. */
    fun header(name: String): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    override fun toString(): String = "HttpRequest(${method.text} ${addressWithoutPath(url)})"

    companion object {
        /** A form post the way the site's Ajax buttons send it. */
        fun postAjaxForm(url: String, fields: List<FormField>): HttpRequest = HttpRequest(
            url = url,
            method = HttpMethod.Post,
            headers = mapOf(
                "Content-Type" to "application/x-www-form-urlencoded; charset=UTF-8",
                "X-Requested-With" to "XMLHttpRequest"
            ),
            body = fields.joinToString("&") { "${formEncode(it.name)}=${formEncode(it.value)}" }
                .toByteArray(Charsets.UTF_8)
        )

        fun ajaxGet(url: String): HttpRequest =
            HttpRequest(url, headers = mapOf("X-Requested-With" to "XMLHttpRequest"))

        /**
         * The Swift escapes everything but ASCII letters, digits and `-._*`, then writes a space as `+`.
         * `URLEncoder` does exactly that: the Swift's `CharacterSet.alphanumerics` would let other scripts' letters
         * through, but `addingPercentEncoding` escapes every character outside ASCII anyway (checked with the Swift:
         * "\u00E9" is "%C3%A9" in both).
         */
        internal fun formEncode(text: String): String = URLEncoder.encode(text, "UTF-8")
    }
}

/** One field of a form to post. Its value can be the password, so `toString` names the field only. */
data class FormField(val name: String, val value: String) {
    override fun toString(): String = "FormField($name)"
}

/** paizo.com's answer. */
class HttpResponse(
    /** The body as it came. Not to be changed: it is shared, not copied, since a PDF can be large. */
    val data: ByteArray,
    val statusCode: Int = 200,
    /** Where the answer came from after redirects, when the client knows. */
    val finalURL: String? = null
) {
    /** The body as UTF-8 text. Invalid bytes are replaced rather than losing the whole page. */
    val text: String
        get() = String(data, Charsets.UTF_8)

    /** Returns the response, or throws when the status is not a success. */
    fun validated(operation: String): HttpResponse {
        if (statusCode in 200 until 300) return this
        throw OrganizedPlayError.Http(operation, statusCode)
    }

    override fun toString(): String = "HttpResponse(HTTP $statusCode, ${data.size} bytes)"
}

/**
 * "https://paizo.com/..." of an address: enough to tell where a request goes, without a session-bound path or query.
 */
internal fun addressWithoutPath(url: String): String {
    val schemeEnd = url.indexOf("://")
    if (schemeEnd < 0) return "..."
    val pathStart = url.indexOfAny(charArrayOf('/', '?', '#'), schemeEnd + 3)
    return if (pathStart < 0) url else url.substring(0, pathStart) + "/..."
}
