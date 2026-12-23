package io.github.scooper4711.chroniclekeeper.screens

/**
 * What the screens do at the largest font sizes, where parts that sit side by side no longer fit beside each other on
 * a phone (the Swift's `LargeTextStack` and its accessibility text sizes, R5.3 and R12.11).
 */
object LargeText {
    /**
     * The font scale from which parts stack. Android's font size setting has steps at 1.3 and 1.5; the Swift stacks
     * from its first accessibility size, 1.65 times the normal text, and not at the one below, 1.35 times.
     */
    const val FROM = 1.5f

    /** Whether parts that sit side by side go one under the other at this font scale. */
    fun stacks(fontScale: Float): Boolean = fontScale >= FROM

    /**
     * How much room `widthDp` is for the text in it: the same at the usual sizes, and at the largest what it would be
     * for text of the normal size. So columns and tiles that hold text keep their words whole.
     */
    fun room(widthDp: Int, fontScale: Float): Int = if (stacks(fontScale)) (widthDp / fontScale).toInt() else widthDp
}
