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

    /**
     * The top bar's title: the open session's adventure (the Swift's `navigationTitle` of the session's page), else
     * the character's name where the detail is on top; null for "Characters".
     */
    fun title(characterName: String?, sessionTitle: String?): String? =
        sessionTitle ?: characterName.takeIf { showsCharacterName }

    /** What Back does, over the session's page when one is open, else over the character on a phone. */
    fun back(isSessionOpen: Boolean): BackAction = when {
        isSessionOpen -> BackAction.CloseSession
        this == Detail -> BackAction.ShowList
        else -> BackAction.None
    }

    companion object {
        /** The narrowest window, in dp, that gets two columns: Material's medium width. */
        const val TWO_COLUMNS_WIDTH = 600

        /** The width of the list beside the detail, in dp. */
        const val LIST_WIDTH = 300

        /** Its width at the largest font sizes, wide enough for a long word of a name (the Swift's `SidebarWidth`). */
        const val LARGE_TEXT_LIST_WIDTH = 400

        /** The layout of a window `widthDp` wide, showing `detail`. */
        fun of(widthDp: Int, detail: DetailState): BrowserLayout = when {
            widthDp >= TWO_COLUMNS_WIDTH -> SideBySide
            detail is DetailState.Character -> Detail
            else -> List
        }

        /**
         * How wide the list is beside the detail in a window `widthDp` wide: wider at the largest font sizes, but never
         * more than half the window there, so that the detail keeps its room.
         */
        fun listWidth(widthDp: Int, fontScale: Float): Int =
            if (LargeText.stacks(fontScale)) (widthDp / 2).coerceIn(LIST_WIDTH, LARGE_TEXT_LIST_WIDTH) else LIST_WIDTH
    }
}

/** What Back does in the browser: close the session's page, leave the character for the list, or nothing. */
enum class BackAction { CloseSession, ShowList, None }
