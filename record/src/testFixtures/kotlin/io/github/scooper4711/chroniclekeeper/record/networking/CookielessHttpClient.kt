package io.github.scooper4711.chroniclekeeper.record.networking

/** A test's client that keeps no cookies: its fresh session is itself, and it has nothing to forget. */
interface CookielessHttpClient : HttpClient {
    override fun freshSession(): HttpClient = this

    override fun forgetSession() {
        // No cookies, nothing to forget.
    }
}
