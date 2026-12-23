package io.github.scooper4711.chroniclekeeper.bundle

import io.github.scooper4711.chroniclekeeper.record.wealth.ItemIconTable
import io.github.scooper4711.chroniclekeeper.record.wealth.ItemPriceList
import io.github.scooper4711.tabletopkit.skins.SkinData
import io.github.scooper4711.tabletopkit.skins.SkinDataException
import java.io.File
import kotlin.system.exitProcess
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Whether the app can read the bundle in [folder]: what Chronicle Keeper's `scripts/make-android-bundle.py` packs, laid
 * out like its checkout. The app itself falls back without a word (no suggestions, a plain icon), so a build checks
 * first. A release's log is public, so it says no more of the bundle than counts, files' places, format numbers and
 * the key in `skins.json` that the skins' reader stopped at.
 */
class BundleCheck(private val folder: File) {
    /**
     * What stops a build from shipping the bundle, in lines for whoever runs the build; none when it can be shipped.
     * A bundle of another layout is not looked at any further. A release never ships the sample.
     */
    fun problems(isRelease: Boolean = false): List<String> {
        val manifest = parsed(MANIFEST) as? JsonObject ?: return listOf("$folder has no readable $MANIFEST")
        val layout = manifest[LAYOUT_KEY].toString()
        if (layout != LAYOUT.toString()) return listOf("The bundle's layout is $layout; this app reads $LAYOUT")
        val sample = listOf("A release must not ship the sample").filter { isRelease && "sample" in manifest }
        return sample + itemProblems(manifest) + iconProblems(manifest) + skinProblems(manifest)
    }

    private fun itemProblems(manifest: JsonObject): List<String> = buildList {
        val count = text(ITEMS)?.let { ItemPriceList.fromJson(it).items.size } ?: 0
        if (count == 0) add("$ITEMS is missing, unreadable or empty")
        if (count != manifest.number("itemCount")) add("$ITEMS has $count items; $MANIFEST says otherwise")
        val licenses = File(folder, LICENSES).listFiles().orEmpty().filter { it.extension == "md" && it.length() > 0 }
        if (licenses.isEmpty()) add("$LICENSES has no license for the items")
    }

    private fun iconProblems(manifest: JsonObject): List<String> = buildList {
        val icons = text("$ICONS/$ICON_TABLE")?.let(::iconFiles) ?: emptySet()
        if (icons.isEmpty()) add("$ICONS/$ICON_TABLE is missing or names no icons")
        if (icons.size != manifest.number("iconCount")) {
            add("$ICON_TABLE names ${icons.size} icons; $MANIFEST says otherwise")
        }
        val unreadable = icons.count { !isWebP(File(folder, "$ICONS/$it")) }
        if (unreadable > 0) add("$unreadable of ${icons.size} icons are missing or not WebP")
    }

    /** Every icon file the app would look for, once each: many items share one. */
    private fun iconFiles(table: String): Set<String> {
        val icons = ItemIconTable(table)
        return table.lines().drop(1).mapNotNull { icons.icon(it.substringBefore('\t')) }.toSet()
    }

    private fun skinProblems(manifest: JsonObject): List<String> {
        val format = manifest["skinsFormat"].toString()
        if (format != SkinData.FORMAT.toString()) {
            return listOf("The bundle's skins are in format $format; this app reads ${SkinData.FORMAT}")
        }
        val skins = text(SKINS) ?: return listOf("$SKINS is missing")
        return try {
            SkinData.read(skins)
            emptyList()
        } catch (error: SkinDataException) {
            listOf("$SKINS can't be read: ${error.message}")
        }
    }

    private fun text(path: String): String? = File(folder, path).takeIf { it.isFile }?.readText()

    private fun parsed(path: String): JsonElement? = try {
        text(path)?.let(Json::parseToJsonElement)
    } catch (unreadable: SerializationException) {
        null
    }

    private fun JsonObject.number(key: String): Int? = (this[key] as? JsonPrimitive)?.content?.toIntOrNull()

    /** A WebP file starts with "RIFF", its length in four bytes, and "WEBP". */
    private fun isWebP(file: File): Boolean {
        if (!file.isFile) return false
        val start = file.inputStream().use { input -> ByteArray(WEBP_HEADER).also { input.read(it) } }
        val header = String(start, Charsets.ISO_8859_1)
        return header.startsWith("RIFF") && header.endsWith("WEBP")
    }

    companion object {
        /** The layout this app reads. Chronicle Keeper raises its own when an app like this one would misread it. */
        const val LAYOUT = 1

        const val MANIFEST = "manifest.json"
        const val ITEMS = "Sources/ChronicleKeeperKit/Resources/Items/items.json"
        const val LICENSES = "Sources/ChronicleKeeperKit/Resources/Items/Licenses"
        const val ICONS = "Sources/ChronicleKeeperLedgerUI/Resources/ItemIcons"
        const val ICON_TABLE = "item-icons.tsv"
        const val SKINS = "Sources/ChronicleKeeperUI/Resources/SkinArt/skins.json"
        private const val LAYOUT_KEY = "layout"
        private const val WEBP_HEADER = 12
    }
}

/**
 * Checks the bundle at the path given and ends the process with what it found: `./gradlew :bundle:checkBundle` runs
 * it. A second argument, `release`, also refuses the sample.
 */
fun main(arguments: Array<String>) {
    val folder = File(requireNotNull(arguments.firstOrNull()) { "Checking the bundle needs its folder" })
    val problems = BundleCheck(folder).problems(isRelease = arguments.getOrNull(1) == "release")
    problems.forEach(System.err::println)
    if (problems.isNotEmpty()) exitProcess(1)
}
