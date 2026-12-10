package io.github.scooper4711.chroniclekeeper.screens

/**
 * What the portrait's menu offers (`CharacterHeader.portraitMenu`), in the Swift's order. "Use Demiplane Portrait" is
 * left out (requirement A1.3), and dropping a picture on the portrait: Android has no drops.
 */
enum class PortraitChoice {
    PasteImage,
    ChoosePhoto,
    ChooseFile,
    Remove;

    companion object {
        /**
         * The menu's items: Paste only when the clipboard holds an image, Remove only when the character has a
         * picture.
         */
        fun menu(hasClipboardImage: Boolean, hasPortrait: Boolean): List<PortraitChoice> =
            listOfNotNull(
                PasteImage.takeIf { hasClipboardImage },
                ChoosePhoto,
                ChooseFile,
                Remove.takeIf { hasPortrait }
            )
    }
}
