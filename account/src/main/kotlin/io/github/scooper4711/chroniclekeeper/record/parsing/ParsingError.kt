package io.github.scooper4711.chroniclekeeper.record.parsing

/** A page didn't look the way the parser expects. */
class ParsingError(val operation: String, val reason: String) : Exception("$operation failed: $reason")
