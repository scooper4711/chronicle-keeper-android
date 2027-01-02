package io.github.scooper4711.chroniclekeeper.importwriter

import io.github.scooper4711.chroniclekeeper.recordimport.ImportAnswers
import io.github.scooper4711.chroniclekeeper.recordimport.ImportFile
import io.github.scooper4711.chroniclekeeper.recordimport.ImportPreview
import java.time.Instant

/** An import the player looks at: what was chosen and answered, and the preview that came of it. */
class ImportPlan internal constructor(
    val files: List<ImportFile>,
    val answers: ImportAnswers,
    val preview: ImportPreview,
    internal val now: Instant
)

/** Why an import, or taking one back, changed nothing. */
sealed class ImportFailure(operation: String, failure: String) : Exception("$operation failed: $failure") {
    /** The record's files can't be read, so nothing may be written over them. */
    class RecordUnreadable : ImportFailure(WRITING, "the record can't be read")

    /** The app shows changes it couldn't save, which going back to the files would lose. */
    class RecordUnsaved : ImportFailure(WRITING, "the record has changes that aren't saved")

    /** The record changed since the preview was made, as by a refresh: the player looks at a new one. */
    class PreviewChanged : ImportFailure(WRITING, "the record changed since the preview")

    class NothingToWrite : ImportFailure(WRITING, "the files bring nothing new")

    /** An import, or taking one back, was cut short: nothing else goes before it is finished or taken back. */
    class EarlierInterrupted : ImportFailure(WRITING, "an earlier one was cut short")

    class NothingToTakeBack : ImportFailure("Taking an import back", "there is none")

    class NothingToFinish : ImportFailure("Finishing an import", "none was cut short")

    /** The files couldn't be written. The record is as it was. */
    class NotSaved(val reason: String) : ImportFailure(WRITING, reason)

    /** Only a part was written, and putting the files back failed too: `interrupted` has it from now on. */
    class PartlySaved(val reason: String) : ImportFailure(WRITING, "$reason; a part of it was written")

    private companion object {
        const val WRITING = "Writing an import"
    }
}

/** An import, or the taking back of one, that was cut short. Either can be finished or taken back. */
data class InterruptedImport(val note: ImportNote, val wasTakingBack: Boolean)

/** What stays when an import is taken back: what was changed since, and sessions that paizo.com lists by now. */
data class TakenBack(val note: ImportNote, val purchases: List<Kept>, val sessions: List<Kept>) {
    data class Kept(
        val character: String,
        /** The item, or the adventure's title. */
        val name: String
    )
}
