package io.github.scooper4711.chroniclekeeper.recordfiles

import io.github.scooper4711.chroniclekeeper.record.storage.DocumentFileName

/**
 * The folders beside the tables in a backup's archive. Inside them every file lies as in the app's own folders:
 * "Chronicles/123456-2001/1234#1.pdf", "Chronicles/Pending/123456-2001/<id>.pdf",
 * "Chronicles/123456-2001/Character Sheet/<name>", "Portraits/<name>.png" and "Boons/<character>/<boon>.pdf".
 */
enum class BackupFolder(val folderName: String) {
    Chronicles("Chronicles"),
    Portraits("Portraits"),
    Boons("Boons");

    companion object {
        /**
         * Whether a name from a file leads to a place below its folder and nowhere else. The app makes a path of it,
         * and moves or deletes what is there, so a stranger's file mustn't be able to say "../".
         */
        internal fun isSafe(name: String, parts: Int): Boolean {
            val names = name.split("/")
            return names.size == parts && names.all(DocumentFileName::isSafe) &&
                name.none { it == '\\' || it.isISOControl() }
        }
    }
}
