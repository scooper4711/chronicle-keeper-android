# The Apple app's saved files

Copies of `settings.json` and `wealth.json` from the Apple app's `Tests/SavedFormats/<version>/`, in the repository
`github.com/scooper4711/chronicle-keeper` at commit
5a98e1e5c0911431e31547915d2490780706f1d8, byte for byte. 1.0.0 had no ledger, so it has no
`wealth.json`. The copies are never edited here: a change belongs in the Apple app, and is copied again from there.

The Apple files are the bare map of characters; Android's own files wrap it as `{"format": 1, "content": ...}`. So
`AppleSavedFormatTest` reads the copies' text with `SavedFormat.json` and the map serializers, not through
`FileCharacterRepository`.

A version's folder copied here is read only once its name is in the version lists of `AppleSavedFormatTest`.

## What isn't copied

- **`account.json`**: the two apps write a campaign differently, on purpose. Apple writes an object,
  `"campaign": {"pathfinder2": {}}` or `"campaign": {"other": {"_0": "XYZ"}}`; Android writes one text,
  `"campaign": "pathfinder2"` or `"campaign": "other:XYZ"`. So Android's reader refuses the Apple file, and nothing in
  the app ever reads one: an account is read again from paizo.com. The formats needn't match (Stephen, 2026-12-09: "I
  don't see any interoperability between android and ios"). Android's own account files are in `saved-format/0.1/`.
- **`sync-state.json`, `icloud-settings.json` and `icloud-wealth.json`**: Android has no sync (requirement A1.6), so
  nothing here would read them. Their dates are seconds since 2001, not ISO 8601 text.
