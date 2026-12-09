# Chronicle Keeper for Android: design

## Modules

- `record/` is the port of the Apple app's `ChronicleKeeperKit`, file for file. It is plain Kotlin with no Android in
  it, so its tests run on any machine in seconds.
- `screens/` holds what each screen shows and what the user does to it: what the SwiftUI views keep in state, the
  waits before a search, the drafts of editors. It is plain Kotlin with tests too, and depends on `record/`.
- `device/` is the Android side of each seam the Swift code has as a protocol, such as the credential store, files,
  the clipboard and PDF drawing. It depends on `record/`.
- `app/` is Jetpack Compose and Material 3, and thin: it joins `screens/` and `device/`.

**The rule: logic goes in `record/` or `screens/`, never in a composable or a view model.** Shipped code in
`record/` and `screens/` uses only Java 8's library, and both carry a gate of 80% line and branch coverage.

## The kit

`kit/` is a git submodule: [tabletop-kit-android](https://github.com/scooper4711/tabletop-kit-android), what the
Tableside Toolkit's Android apps share. Its build conventions (`tabletopkit.kotlin-module`) come through
`includeBuild("kit/build-logic")`, and its skin modules (`:kit-skins`, `:kit-skin-compose`) are built as part of this
build, with this build's versions in `gradle/libs.versions.toml`.

## Following the Apple app

The port follows one commit of the Apple app, named in `PORTED_FROM` at the root. Everything below reads the Apple
app at that commit, so its checkout may be on any branch. `CHRONICLE_KEEPER` says where that checkout is; the default
is `../chronicle-keeper`, beside this one.

- `scripts/port-census.sh` lists every Swift source and every Swift test file at the pin with what the port has of it:
  a Kotlin file of the same name, or a reason it is left out. A test row is green when the Kotlin file has at least
  as many tests. Given file names (`CreditApplier CreditApplierTests`) it prints only those, and exits 1 while one is
  red: that is how a change shows it is done. `make census` runs it.
- `port-notes.tsv` holds what the census can't find by name: a file left out, with the reason, or a Kotlin file
  with another name (`as:<Name>`). A row that names no Swift file at the pin is an error, so the list can't rot.
  A test file is judged by its own row only: one that also tests a source that is ported stays wanted when the
  source it is named after is left out, and its row says how many of its tests the port owes (`as:<Name>:<number>`).
- The counts are counts of text, so a green row says the tests are written. CI says they run.
- `scripts/upstream-changes.sh` fetches the Apple app and lists the commits since the pin that touch its model,
  views, tests or specs. Run it before moving the pin; moving it is a change of its own.
- `scripts/update-fixtures.sh` copies the Apple app's test fixtures at the pin into `record/src/test/resources/fixtures`
  and notes the pin beside them. Fixtures are never edited by hand: change them upstream, move the pin, copy again.

## Apple to Android, seam by seam

| Apple | Android |
| --- | --- |
| `URLSessionHTTPClient` | OkHttp, with cookies kept in memory only |
| `KeychainCredentialStore` | A key in the Android Keystore that encrypts a small file in the app's no-backup folder; it stays on the device |
| `ChroniclePDF` (pictures into a PDF) | `android.graphics.pdf.PdfDocument` |
| `OrganizedPlayCardTrimmer` (PDF boxes) | The page drawn with `PdfRenderer`, trimmed by ink as the Swift does |
| PDFKit views, Quick Look | Pages drawn by `PdfRenderer`; Open and Share hand the file to other apps; Print through `PrintManager` |
| iCloud Drive folders (`BoonLibrary`, `ChronicleLibrary`) | The same folder layout under the app's files folder |
| `@Observable` `CharacterStore`, actors | A plain class with `StateFlow`s, and a `Mutex` where the Swift has an actor |
| `UserDefaults` (folded sections, the Style setting) | DataStore, on the device only |
| Photo picker, pasteboards | Android's photo picker, `ClipboardManager` |
| SF Symbols | Material Symbols as vector drawables; the app's own symbol converted from its SVG |
| The faction emblems | This repository's own copies |
| `-demo` | A "Try the demo" button on the sign-in screen, and an intent extra for tests |

Nothing is read from a chronicle sheet (A1.4), so the Apple app's `PDFTextLines`, `SheetReader`,
`SheetInterpreter` and what only serves them are not ported: `port-notes.tsv` lists each. A sheet is a PDF, or a
photo the device's camera app hands back, and the user types its values (A2.2). What the Apple app does with a
read value (`SheetReading`, `SheetDraft`, `SheetChecker`) is ported and fed with the typed ones.

The app's manifest turns Android's backup off, and its extraction rules leave everything out of a transfer to a
new device (A2.3). Android's backup holds 25 MB per app and nothing above that, which chronicle sheets pass.
