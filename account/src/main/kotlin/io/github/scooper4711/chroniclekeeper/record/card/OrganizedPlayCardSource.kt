package io.github.scooper4711.chroniclekeeper.record.card

/**
 * Where the Organized Play ID card comes from: paizo.com, or a stand-in in tests. In the Swift it is in
 * `OrganizedPlayCard.swift`, whose card text comes with the card's package.
 */
interface OrganizedPlayCardSource {
    /** The card's PDF as paizo.com hands it over, or null when the site answers with a page instead. */
    suspend fun cardPDF(link: OrganizedPlayCardLink): ByteArray?
}
