package io.github.scooper4711.chroniclekeeper.screens

/**
 * How the browser lays out its list and its detail (`NavigationSplitView`): side by side where the window has room,
 * else one over the other, the detail on top while a character is shown and Back taking it away.
 */
enum class BrowserLayout {
    /** The sidebar and the detail in two columns: a tablet, or a phone on its side. */
    SideBySide,

    /** The sidebar alone, on a phone with no character shown. */
    List,

    /** A character's detail over the sidebar, on a phone; Back returns to the list. */
    Detail;

    /** The top bar says the character's name, as the Swift's navigation title does, where the detail is on top. */
    val showsCharacterName: Boolean
        get() = this == Detail

    companion object {
        /** The narrowest window, in dp, that gets two columns: Material's medium width. */
        const val TWO_COLUMNS_WIDTH = 600

        /** The layout of a window `widthDp` wide, showing `detail`. */
        fun of(widthDp: Int, detail: DetailState): BrowserLayout = when {
            widthDp >= TWO_COLUMNS_WIDTH -> SideBySide
            detail is DetailState.Character -> Detail
            else -> List
        }
    }
}
