package io.github.scooper4711.chroniclekeeper.record.wealth

// Generated on 2026-11-29 from Archives of Nethys (each item's Access line and PFS note) and Paizo's Character Options
// page (paizo.com/pathfindersociety/characteroptions, last updated 4 November 2026), matched to the pf2e item data by
// name and book. Only items of standard availability: a Limited one needs a boon however common it is. Access tied
// to a lodge, a faction or a region (the boarding pike, the emergency disguise) isn't everyone's, so it isn't here.

/**
 * One item the Pathfinder Society lets every character buy, and the IDs it has in the item data. An empty `ids` is
 * an item the data doesn't price, still found by its name when typed by hand.
 */
data class SocietyAccessItem(val name: String, val ids: List<String>)

/**
 * The items, by book: their name, and their IDs in the item data (none for one the data doesn't price, which
 * is still found by name when typed by hand). `SocietyAccess` (a later package) reads this table.
 */
internal object SocietyAccessTable {
    val table: List<SocietyAccessItem> = listOf(
        // Lost Omens: Pathfinder Society Guide. Access: "Member of the Pathfinder Society."
        SocietyAccessItem("Aeon Stone (Agate Ellipsoid)", listOf("pf2e/47FmnpSOE96SJ8H4")),
        SocietyAccessItem("Aeon Stone (Azure Briolette)", listOf("pf2e/f9vNVQ2v45mDI8Xr")),
        SocietyAccessItem("Aeon Stone (Dusty Rose Prism)", listOf("pf2e/TKr8IL5F3cxsfHPH")),
        SocietyAccessItem("Aeon Stone (Pale Orange Rhomboid)", listOf("pf2e/U1GAAGhbzX9Lynq0")),
        SocietyAccessItem("Aeon Stone (Pearlescent Pyramid)", listOf("pf2e/5SKGqxahAGsJgzRF")),
        SocietyAccessItem("Aeon Stone (Pearly White Spindle)", listOf("pf2e/4A8SFipG78SMWQEU")),
        SocietyAccessItem("Clockwork Dial", listOf("pf2e/937vrPcl9rpzdtJw")),
        SocietyAccessItem("Cold Iron Blanch", emptyList()),
        SocietyAccessItem("Cold Iron Blanch (Greater)", listOf("pf2e/WXnGIl4d62detRlf")),
        SocietyAccessItem("Cold Iron Blanch (Lesser)", listOf("pf2e/cImNgwDCqwa6Dil1")),
        SocietyAccessItem("Cold Iron Blanch (Moderate)", listOf("pf2e/jnCP2zYJamUeZsJC")),
        SocietyAccessItem("Comealong", listOf("pf2e/4QufuSeCbjDD2hMa")),
        SocietyAccessItem("Depth Gauge", listOf("pf2e/7HHKalX0yYJSHROS")),
        SocietyAccessItem("Elemental Wayfinder (Air)", listOf("pf2e/SMBPvsZH7yAsGSQa")),
        SocietyAccessItem("Elemental Wayfinder (Earth)", listOf("pf2e/PMmJ47MLUXAWmXFg")),
        SocietyAccessItem("Elemental Wayfinder (Fire)", listOf("pf2e/JhDhFq2JGBGR2lwb")),
        SocietyAccessItem("Elemental Wayfinder (Water)", listOf("pf2e/QZliTmapMRrEJ6q8")),
        SocietyAccessItem("Everyneed Pack", listOf("pf2e/P8xfjaEsrcKxl7k0")),
        SocietyAccessItem("False Manacles", listOf("pf2e/DAqI0GwKuRwBagz5")),
        SocietyAccessItem("Familiar Satchel", listOf("pf2e/xE2CGurZp4eHc1Oc")),
        SocietyAccessItem("Fashionable Wayfinder", listOf("pf2e/XLGJ1bLhMtP1jc2w")),
        SocietyAccessItem("Glass Cutter", listOf("pf2e/wewWxypLaXcHjJ5P")),
        SocietyAccessItem("Grappling Arrow", emptyList()),
        SocietyAccessItem("Grappling Bolt", emptyList()),
        SocietyAccessItem("Homeward Wayfinder", listOf("pf2e/sRpA9sGZe1P0EERB")),
        SocietyAccessItem("Hummingbird Wayfinder", listOf("pf2e/o5jn0wvPaSh65p3J")),
        SocietyAccessItem("Quill of Passage", listOf("pf2e/idAyVZxTkPSNLbnt")),
        SocietyAccessItem("Replacement Filter (Level 1)", listOf("pf2e/khU38JBZBOAxWzhY")),
        SocietyAccessItem("Replacement Filter (Level 10)", listOf("pf2e/vuvRsWXrzHbs0tF5")),
        SocietyAccessItem("Replacement Filter (Level 5)", listOf("pf2e/CtAg4DpSssKBIw8R")),
        SocietyAccessItem("Rubbing Set", listOf("pf2e/QFAHoE7FJ9TPCGWL")),
        SocietyAccessItem("Shield Sconce", listOf("pf2e/XV2EHt1RWHqzPeUT")),
        SocietyAccessItem("Spectacles of Understanding", listOf("pf2e/x4l3JjePzROLDSK6")),
        SocietyAccessItem("Spectacles of Understanding (Greater)", listOf("pf2e/ZKFmyG9fIoQWIrql")),
        SocietyAccessItem("Stiletto Pen", listOf("pf2e/Hh3F4DEP6aVulwQN")),
        SocietyAccessItem("Thieves' Tools (Concealable Picks)", listOf("pf2e/TxMFNfkoccirCitP")),
        SocietyAccessItem("Thieves' Tools (Concealable)", listOf("pf2e/Ejmv9IHGp9Ad9dgu")),
        SocietyAccessItem("Water Purifier", listOf("pf2e/kDrlBnkDMVxPrahI")),
        SocietyAccessItem("Wax Key Blank", listOf("pf2e/w5pzAwbKGLOOomrK")),
        // Lost Omens Character Guide. Access: "A character who is a member of the Pathfinder Society has access to
        // this option."
        SocietyAccessItem("Arcane Scroll Case of Simplicity", listOf("pf2e/vxBcsWCjWd6DZ0Jz")),
        SocietyAccessItem("Bi-Resonant Wayfinder", listOf("pf2e/LDVqBvMNNcRBucW1")),
        SocietyAccessItem("Divine Scroll Case of Simplicity", listOf("pf2e/9zdm3EyEQXgMox8b")),
        SocietyAccessItem("Fortifying Pebble", listOf("pf2e/aQ4Q8Rq6ntWaHcIv")),
        SocietyAccessItem("Occult Scroll Case of Simplicity", listOf("pf2e/EGYcFO9eYfajGKEf")),
        SocietyAccessItem("Pathfinder Chronicle", listOf("pf2e/bbSc1VU1LiQqReKd")),
        SocietyAccessItem("Pathfinder's Coin", listOf("pf2e/sZxPKnLtspXPRDNb")),
        SocietyAccessItem("Pathfinder's Pouch", listOf("pf2e/0c7zLY9c88K2n0GC")),
        SocietyAccessItem("Primal Scroll Case of Simplicity", listOf("pf2e/mqOjTuUHv4cRdt2N")),
        SocietyAccessItem("Scroll Case of Simplicity", emptyList()),
        SocietyAccessItem("Shining Wayfinder", listOf("pf2e/z6eQdPTgSxTLR1Qr")),
        SocietyAccessItem("Vanishing Wayfinder", listOf("pf2e/SCkQb4QdFWkATiby")),
        // Lost Omens World Guide. Character Options: "All characters have access to the archaic wayfinder (page 17)."
        SocietyAccessItem("Archaic Wayfinder", listOf("pf2e/hyMbJb2MRF5beIaU")),
        // Treasure Vault. Character Options and its PFS note: "All characters have access to this item" (the everyneed
        // pack).
        SocietyAccessItem("Everyneed Pack", listOf("pf2e/P8xfjaEsrcKxl7k0")),
        SocietyAccessItem("Everyneed Pack (Greater)", listOf("pf2e/31tSOy1iHCjNNd4N")),
        // Lost Omens: Rival Academies. Character Options: "All Pathfinders have access to … the prankster's
        // perpetual pieplate (page 105)."
        SocietyAccessItem("Prankster's Perpetual Pieplate", listOf("pf2e/dzwHxy09Xql3kIPd")),
        // Player Core. Character Options: "All characters have access to the scholarly journal, scholarly journal
        // compendium, survey map, and survey map atlas."
        SocietyAccessItem("Scholarly Journal", listOf("pf2e/hywANJCzT7hMgWna")),
        SocietyAccessItem("Scholarly Journal Compendium", listOf("pf2e/5rkGXSbaqBbY4MiR")),
        SocietyAccessItem("Survey Map", listOf("pf2e/UhcRWtnjU2WLSClx")),
        SocietyAccessItem("Survey Map (Atlas)", listOf("pf2e/1M4SSDuTv2SwBltC")),
        // GM Core. Character Options: all Pathfinders have access to the staff of the unblinking eye; the wayfinder as
        // above.
        SocietyAccessItem("Staff of the Unblinking Eye", listOf("pf2e/uhsVSBF4f3D5oym0")),
        SocietyAccessItem("Staff of the Unblinking Eye (Greater)", listOf("pf2e/jUL4ZdztH8VODBuv")),
        SocietyAccessItem("Staff of the Unblinking Eye (Major)", listOf("pf2e/APjEozp9ibSFV7zM")),
        // Core Rulebook, and GM Core's reprint. Character Options: "All characters have access to the wayfinder (page
        // 617)"; GM Core's Access: "member of the Pathfinder Society."
        SocietyAccessItem("Wayfinder", listOf("pf2e/gbwr57aT9ou8yKWT")),
        SocietyAccessItem("Wayfinder", listOf("pf2e/gbwr57aT9ou8yKWT"))
    )
}
