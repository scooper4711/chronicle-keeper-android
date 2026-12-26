package io.github.scooper4711.chroniclekeeper.demiplane

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DemiplaneSheetTest {
    @Test
    fun aSheetLinkLosesItsQueryAndFragment() {
        assertEquals(SHEET, DemiplaneSheet.of("$SHEET?tab=feats#top")?.address)
    }

    @Test
    fun aLinkIsReadAsABrowserReadsIt() {
        val links = listOf(
            " $SHEET ", "$SHEET/", SHEET.replace("https://app", "HTTPS://APP"), SHEET.replace(".com/", ".com:443/")
        )
        for (link in links) assertEquals(SHEET, DemiplaneSheet.of(link)?.address, link)
    }

    @Test
    fun otherLinksAreNotSheets() {
        val links = listOf(
            "", "Demiplane", "https://pathbuilder2e.com/app.html?v=1",
            SHEET.replace("https", "http"),
            SHEET.replace(".com/", ".com:8443/"),
            "$SHEET/feats",
            SHEET.dropLast(1),
            "https://app.demiplane.com/nexus/pathfinder2e/character-sheet/abc",
            "https://app.demiplane.com/nexus//character-sheet/$ID",
            "https://app.demiplane.com/nexus/pathfinder2e/compendium/$ID",
            "https://app.demiplane.com/other/pathfinder2e/character-sheet/$ID"
        )
        for (link in links) assertNull(DemiplaneSheet.of(link), link)
    }

    @Test
    fun aHostThatOnlyLooksLikeDemiplanesIsNone() {
        val hosts = listOf(
            "app.demiplane.com.example.org", "app.demiplane.com@example.org", "player@app.demiplane.com",
            "player:secret@app.demiplane.com", "example.org\\@app.demiplane.com", "example.org#app.demiplane.com",
            "notapp.demiplane.com", "demiplane.com", "www.app.demiplane.com", "app.demiplane.com."
        )
        for (host in hosts) assertNull(DemiplaneSheet.of(SHEET.replace("app.demiplane.com", host)), host)
    }

    private companion object {
        const val ID = "00000000-1111-4222-8333-444444444444"
        const val SHEET = "https://app.demiplane.com/nexus/pathfinder2e/character-sheet/$ID"
    }
}
