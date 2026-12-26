package io.github.scooper4711.chroniclekeeper.screens

/**
 * What the portrait's menu offers (`CharacterHeader.portraitMenu`), in the Swift's order. Dropping a
 * picture on the portrait is left out: Android has no drops.
 */
enum class PortraitChoice {
    PasteImage,
    UseDemiplane,
    ChoosePhoto,
    ChooseFile,
    Remove;

    companion object {
        /**
         * The menu's items: Paste only when the clipboard holds an image, Demiplane only when the character's sheet
         * is there (`DemiplanePortrait.offer`), Remove only when the character has a picture.
         */
        fun menu(hasClipboardImage: Boolean, hasDemiplaneSheet: Boolean, hasPortrait: Boolean): List<PortraitChoice> =
            listOfNotNull(
                PasteImage.takeIf { hasClipboardImage },
                UseDemiplane.takeIf { hasDemiplaneSheet },
                ChoosePhoto,
                ChooseFile,
                Remove.takeIf { hasPortrait }
            )
    }
}
