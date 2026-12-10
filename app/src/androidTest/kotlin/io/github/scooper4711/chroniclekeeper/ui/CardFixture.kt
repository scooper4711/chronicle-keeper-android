package io.github.scooper4711.chroniclekeeper.ui

import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import io.github.scooper4711.chroniclekeeper.AppLaunch
import io.github.scooper4711.chroniclekeeper.device.card.CardTrimmer
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking

/** A made-up ID card for the card view's tests: a Letter page with a gray card's worth of ink, trimmed to the card. */
object CardFixture {
    /** The ink's gray, darker than anything a white card or the app's theme would show at the card's middle. */
    const val INK_GRAY = 77

    /** The trimmed card's PDF, 252 x 144 points. */
    fun trimmedCard(): ByteArray = runBlocking { CardTrimmer(AppLaunch.app.cacheDir).trim(letterPage()) }

    private fun letterPage(): ByteArray {
        val document = PdfDocument()
        try {
            val page = document.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
            val ink = Paint().apply { color = Color.rgb(INK_GRAY, INK_GRAY, INK_GRAY) }
            page.canvas.drawRect(63f, 17f, 63f + 252f, 17f + 135f, ink)
            document.finishPage(page)
            return ByteArrayOutputStream().also { document.writeTo(it) }.toByteArray()
        } finally {
            document.close()
        }
    }
}

/** Keeps what was copied, in place of the system clipboard. */
class MemoryClipboard : Clipboard {
    val copied = mutableListOf<String>()

    override fun copy(text: String) {
        copied += text
    }
}
