package io.github.scooper4711.chroniclekeeper.record.networking

import io.github.scooper4711.chroniclekeeper.record.Fixture
import io.github.scooper4711.chroniclekeeper.record.store.keptPassword
import io.github.scooper4711.tabletopkit.accounts.InMemoryCredentialStore
import io.github.scooper4711.tabletopkit.http.HttpMethod
import io.github.scooper4711.tabletopkit.http.html
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * A new password is checked in a session of its own (#44): a session still signed in as someone else can't make a
 * wrong password look right, and once the password is kept, the working session is dropped, as the Swift does.
 */
class SignInSessionTest {
    @Test
    fun aWrongPasswordIsRefusedThoughTheWorkingSessionIsSignedIn() = runTest {
        // The working session still shows another account's Summary tab; the fresh one is signed out.
        val working = signedInStub()
        val fresh = signedInStub()
        fresh.on("myAccount/player") { html(Fixture.text("sign-in")) }
        fresh.on("/ajax/", HttpMethod.Post) { html(Fixture.text("sign-in-rejected-ajax")) }
        working.fresh = fresh
        val store = InMemoryCredentialStore()
        val client = OrganizedPlayClient(working, keptPassword(store))
        assertFailsWith<OrganizedPlayError.SignInRejected> { client.signIn(sampleAccount) }
        assertNull(store.load())
        assertTrue(working.sentRequests.isEmpty())
    }

    @Test
    fun anAcceptedPasswordIsKeptAndTheWorkingSessionDropped() = runTest {
        val working = signedInStub()
        val fresh = signedInStub()
        working.fresh = fresh
        val store = InMemoryCredentialStore()
        OrganizedPlayClient(working, keptPassword(store)).signIn(sampleAccount)
        assertEquals(sampleAccount, store.load())
        assertTrue(working.sentRequests.isEmpty())
        assertEquals(1, fresh.sentRequests.count { it.method == HttpMethod.Post })
        assertEquals(1, working.forgotten)
    }

    @Test
    fun signingOutForgetsTheSession() {
        val stub = signedInStub()
        OrganizedPlayClient(stub, keptPassword()).signOut()
        assertEquals(1, stub.forgotten)
    }
}
