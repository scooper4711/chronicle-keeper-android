package io.github.scooper4711.chroniclekeeper.screens

/** How the adventures table orders its rows (`AdventureSort`). */
enum class AdventureSort(val displayName: String) {
    /** The site's own order: newest first. */
    Date("Date"),

    /**
     * The order credit was actually banked (`SessionProgress.applyOrder`): a held Chronicle sorts with the sessions
     * that finally caught the character up to it, not where it was originally played.
     */
    Level("Level")
}
