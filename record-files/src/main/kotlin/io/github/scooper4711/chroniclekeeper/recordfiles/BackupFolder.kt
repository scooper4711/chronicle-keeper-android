package io.github.scooper4711.chroniclekeeper.recordfiles

/**
 * The folders beside the tables in a backup's archive. Inside them every file lies as in the app's own folders:
 * "Chronicles/123456-2001/1234#1.pdf", "Chronicles/Pending/123456-2001/<id>.pdf",
 * "Chronicles/123456-2001/Character Sheet/<name>", "Portraits/<name>.png" and "Boons/<character>/<boon>.pdf".
 */
enum class BackupFolder(val folderName: String) {
    Chronicles("Chronicles"),
    Portraits("Portraits"),
    Boons("Boons")
}
