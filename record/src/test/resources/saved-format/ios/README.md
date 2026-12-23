# The Apple app's saved files

Copies of the Apple app's `Tests/SavedFormats/1.4.0/` and `Tests/SavedFormats/1.5.0/` (its `settings.json` and
`wealth.json`), from the repository `github.com/scooper4711/chronicle-keeper` at commit
a5e170e1f4aa256b2e313b25598e8d3438b4caca, byte for byte. The copies are never edited here: a change belongs in the
Apple app, and is copied again from there.

The Apple files are the bare map of characters; Android's own files wrap it as `{"format": 1, "content": ...}`. So
`AppleSavedFormatTest` reads the copies' text with `SavedFormat.json` and the map serializers, not through
`FileCharacterRepository`.
