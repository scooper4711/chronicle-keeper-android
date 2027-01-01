package io.github.scooper4711.chroniclekeeper.files

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import org.w3c.dom.Node

/** The provider's folders (`res/xml/file_paths.xml`) are the five the app hands files on from, and no others. */
class PdfFoldersTest {
    @Test
    fun thePlacesAreTheFiveFoldersFilesAreHandedOnFrom() {
        assertEquals(
            listOf(
                PdfFolders.Place(PdfFolders.Root.FILES, "Account/Boons"),
                PdfFolders.Place(PdfFolders.Root.FILES, "Account/Chronicles"),
                PdfFolders.Place(PdfFolders.Root.CACHE, "Demo Boons"),
                PdfFolders.Place(PdfFolders.Root.CACHE, "Demo Chronicles"),
                PdfFolders.Place(PdfFolders.Root.CACHE, "Sheet Pictures")
            ),
            PdfFolders.places
        )
    }

    @Test
    fun theProviderServesExactlyThosePlaces() {
        assertEquals(PdfFolders.places, declaredPlaces())
    }

    @Test
    fun theAuthorityIsTheApplicationIdWithFiles() {
        assertEquals("io.github.example.files", PdfFolders.authority("io.github.example"))
    }

    private fun declaredPlaces(): List<PdfFolders.Place> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/xml/file_paths.xml"))
        val elements = document.documentElement.childNodes
        return (0 until elements.length).map { elements.item(it) }.filter { it.nodeType == Node.ELEMENT_NODE }
            .map { node ->
                val root = when (node.nodeName) {
                    "files-path" -> PdfFolders.Root.FILES
                    "cache-path" -> PdfFolders.Root.CACHE
                    else -> error("file_paths.xml: ${node.nodeName} serves a folder the app keeps no PDFs in")
                }
                PdfFolders.Place(root, node.attributes.getNamedItem("path").nodeValue.trimEnd('/'))
            }
    }
}
