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

How PDFs are read for their text and how handwriting is recognized are still to be decided.
