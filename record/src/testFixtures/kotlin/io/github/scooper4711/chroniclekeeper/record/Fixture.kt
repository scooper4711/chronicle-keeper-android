package io.github.scooper4711.chroniclekeeper.record

import io.github.scooper4711.chroniclekeeper.record.parsing.ParsingError
import io.github.scooper4711.chroniclekeeper.record.parsing.SessionsPage
import io.github.scooper4711.chroniclekeeper.record.parsing.SessionsPageParser

/** Sanitized copies of the My Organized Play pages (fictional names, player 123456, made-up events). */
object Fixture {
    fun text(name: String): String {
        val stream = Fixture::class.java.getResourceAsStream("/fixtures/$name.html")
            ?: throw ParsingError("Loading fixture $name", "not on the class path")
        return stream.use { it.readBytes().toString(Charsets.UTF_8) }
    }

    fun sessionsPage1(): SessionsPage = SessionsPageParser.page(text("sessions-page1"))

    fun sessionsPage2(): SessionsPage = SessionsPageParser.page(text("sessions-page2-ajax"))
}
