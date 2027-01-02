# Chronicle Keeper for Android: design

## Modules

- `adventures/` is the port of the Apple app's `PublishedAdventures`: how published adventures are named, numbered and
  leveled, and the covers the app ships for them. It knows nothing of the player's record, so tabletop-kit-android can
  take it once a second app needs it. That is also why its cover table goes by a campaign's short name ("PFS2").
- `record/` and `account/` are the port of the Apple app's `ChronicleKeeperKit`, file for file. Both are plain Kotlin
  with no Android in them, so their tests run on any machine in seconds.
  - `record/` is what a record means: levels, gold, rewards, what a chronicle sheet says. It has no network and no
    files, and depends on `adventures/`.
  - `account/` is where a record comes from and where it is kept: paizo.com, Warhorn's search, the saved files, the
    store and the demo. It depends on `record/`, never the other way around, and neither do `record/`'s tests.
  - Packages keep their names, so three lie in both. `catalog`: the searches, the covers and Warhorn are in
    `account/`. `parsing`: the page parsers are in `account/`, `AdventureClassifier` and `AdventureLevels` in
    `record/`. `storage`: what reads and writes files is in `account/`; `SavedFormat`, `DocumentFileName` and
    the two serializers are in `record/`.
  - The demo has no module of its own: `AccountSession` starts it, and it is made of the store's and the client's types.
  - The factories that both modules' tests use are `record/`'s test fixtures; the stubs of paizo.com and the store are
    `account/`'s.
- `record-files/` is the port of the Apple app's `RecordFiles`: the CSV files of a backup and an import, to text and
  back. It opens no file. It depends on `record/`.
- `record-import/` is the port of the Apple app's `RecordImport`: what a player's files would change, worked out before
  anything is written. It depends on `record-files/`.
- `import-writer/` is the port of the Apple app's `ImportWriter`: it writes an import into the record, finishes one that
  was cut short, and takes one back. It depends on `account/` and `record-import/`, and nothing in the app uses it yet.
- `screens/` holds what each screen shows and what the user does to it: what the SwiftUI views keep in state, the
  waits before a search, the drafts of editors. It is plain Kotlin with tests too, and depends on `account/`.
- `demiplane/` asks the one other site the app reads, Demiplane, for a character's portrait. It is plain Kotlin with
  tests, under the same gate, and depends on `account/` for its errors; `screens/` depends on it.
- `device/` is the Android side of each seam the Swift code has as a protocol, such as the credential store, files,
  the clipboard and PDF drawing. It depends on `account/`.
- `sign-in/` is the sign-in screen and Update Password in Compose. It knows `screens/` and nothing of `app/`, which hands in what is the
  app's own, such as the About button.
- `ledger-ui/` draws the ledger, the purchase editor and Sell Inventory in Compose. It knows `screens/` and `controls/`, and nothing of `app/`.
- `sheets-ui/` draws a chronicle sheet with its menu and its typed values, and every PDF the app shows, in Compose. It
  also opens, shares and prints a file. It knows `screens/`, `controls/` and `device/`, and nothing of `app/`.
- `controls/` holds the small parts that more than one of these draws with: a section that folds, a typed field, text
  styles, and reading a file the user picked. It knows `screens/` only.
  - The `ui` package lies in `app/`, `ledger-ui/`, `sheets-ui/` and `controls/`, and `files` in the last two: packages
    kept their names when code moved.
- `app/` is Jetpack Compose and Material 3, and thin: it joins `screens/` and `device/`.
- `bundle/` isn't in the app: it is the build's check that the app can read the item prices and icons it ships.

**The rule: logic goes in `adventures/`, `record/`, `record-files/`, `record-import/`, `account/`, `import-writer/`,
`screens/` or `demiplane/`, never in a composable or a view model.** Shipped code in these uses only Java 8's library, and each carries a gate of 80% line and
branch coverage.

## The kit

`kit/` is a git submodule: [tabletop-kit-android](https://github.com/scooper4711/tabletop-kit-android), what the
Tableside Toolkit's Android apps share. Its build conventions (`tabletopkit.kotlin-module`) come through
`includeBuild("kit/build-logic")`, and its skin modules (`:kit-skins`, `:kit-skin-compose`) are built as part of this
build, with this build's versions in `gradle/libs.versions.toml`.

## Saved files

The files Android saves are its own: the format is what kotlinx.serialization writes for the ported types, and no
file travels between this app and the Apple app. Every saved type is `@Serializable`, and every file is read and
written through one `Json`, `SavedFormat` in `record/`: pretty-printed, nulls left out, defaults written. It refuses
unknown keys, because a file this build can't fully read must fail loudly: read leniently, it would be saved again
without what it didn't understand, and that data would be lost.

One property is left out while empty, against "defaults written": `CharacterWealth.earnedIncome`
(`@EncodeDefault(NEVER)`). Written always, every `wealth.json` would gain the key at its next save; left out, only a
ledger with income changes, and 0.1.2's files are saved again as they were. A later map added to a saved type should do
the same, and `pregenLevels` and `creditTimings` (R2.13) and `chronicleNumbers` (R2.15) do. `chronicleNumbers` holds
only the numbers the player typed, since a counted one would be wrong as soon as an older session is reported late; one
outside 1 to 999 reads as none. `creditTimings` keeps each choice as its raw text, so a value this version doesn't know
reads as no choice and is written back as it was. 0.4.0 does so with `whenPlayed`, the third choice, which came after
it: it goes on holding such a session, and loses nothing.

A 0.3 ledger read by 0.2.0 is called "can't be read", not "saved by a newer version", because the format number stays 1
and the unknown key is found later, when the content is read (`SavedFileFormat.decode`); `earnedIncome` and
`pregenLevels` did the same. So does a 0.8 ledger with a typed Chronicle number: 0.7.0 refuses it, saves nothing over
it, and reads it again once every number is emptied.

`SheetReading.origin` (#310 there) is absent for a chronicle sheet and "spreadsheet" for a session that an import made, so
only a ledger with such a session gains it. 0.7.0 refuses that ledger too and saves nothing over it. A word this version
doesn't know is kept. When the player adds a chronicle sheet to the session, the new reading has no origin.

An enum is saved as its Swift raw value. A campaign is one text (`pathfinder2`, or `other:XYZ`), a date is ISO 8601
text to the second in UTC, and a sheet's day stays the text it is.

**Golden files** prove it. Each version that is released has a folder under
`account/src/test/resources/saved-format/<version>/` with one file per saved type, made-up data. A test reads each
file and writes it back byte for byte. Those files are never edited: a later version adds its own folder and must
still read the old ones, because users' data has to survive an update.

## Files for a backup and an import

`record-files/` writes and reads the same files as the Apple app, whose design.md says what they hold and why ("Files
for a backup and an import"). What one app saves, the other reads: both are held to the samples in the Apple app's
`Tests/RecordFileSamples`. `scripts/update-record-samples.sh <commit>` copies them here. They have a pin of their own,
beside them, since the format is newer than the commit in `PORTED_FROM`.

Three things differ:

- `backup.csv` names the app "Chronicle Keeper for Android".
- A sheet's Source can be "typed", which the Apple app reads as "recognized": only the confirmation's sentence differs.
- The archive around the files isn't here yet.

The limits of a file's numbers are the limits of the app's own fields, so what is typed can always be backed up and
read again. That is why a price, too, stops at 100,000,000 gold pieces or credits (`Money.LARGEST_AMOUNT`). Kotlin's
numbers overflow without a sign, so a huge one would quietly make the ledger wrong. An amount that is stored already
is never refused.

The app makes a path of a portrait's name and of a waiting sheet's, and moves or deletes the file there. So both have
to be plain names (`DocumentFileName.isPlain`), from a file and from the app's own saved data alike.

## What an import would change

`record-import/` works out the same as the Apple app, whose design.md has the rules ("What an import would change"):
`RecordImport.preview` gets the files' bytes, what the app has, the player's answers and the time, and gives the preview
with the exact values to write. Both apps are held to the cases in `import/` beside the samples above: the same files
and answers give the same preview and the same record afterward. So a rule changes there first, with its case.

What is Android's own:

- `CharacterChange.appliedTo` gives the changed settings back, as the saved types here can't be changed in place. It is
  the only way in, for the preview's own reckoning and for writing.
- The limits are the Apple app's, so that both take the same files, though one of their reasons (the room in iCloud)
  doesn't exist here.
- A session that an import adds has a reading with the source "recognized", as in the Apple app. "Typed" is for a sheet
  whose values the user typed.
- The answers are saved by this app for itself. Only their words are the Apple app's, as the cases have them.

### What it changed, and undoing it

`tracesBetween` keeps both the old and the new value of everything an import changes (`CharacterTrace`). The rules for
finishing and taking back work on that alone and store nothing. They are the Apple app's ("When the app ends in the
middle of it" and "Taking an import back" in its design.md): a value goes in only where what stood there before still
stands, and comes out only where the import's value still stands. Every shared case is also taken back and finished.

`RecordTable` lists the nine tables an import writes into once, and tracing, finishing and taking back all go through
that list. The Apple app names each table in each of them. A test counts the fields of `CharacterTrace` against it.

## Writing an import, and undoing it

`import-writer/` follows "Writing an import", "When the app ends in the middle of it" and "Taking an import back" in the
Apple app's design.md. Nothing in the app calls it yet. `RecordImporter.interrupted` has to be asked at the app's start,
before anything refreshes or saves.

**What is stored.** `Imports` in the account's folder has a numbered folder for each import. In it is the note, a saved
file like the others (`SavedFileFormat`, format 1), whose name says how far the import is: `importing.json`,
`finished.json` or `taking-back.json`. The byte copies of the record's files are beside it, in `before` and
`before-the-rest`, until the import is finished. A note that a newer version wrote, or that can't be read, is left alone
and not offered.

**An undo doesn't survive a new phone.** Android's backup has only the files its rules name, and `Imports` isn't one of
them: an import can be undone on this device only. When half an import comes to another phone that way, nothing asks
about it, and importing the same files again fills in the rest.

**Each step is on the disk before the next one starts.** Writing a file through to the disk doesn't do that for its name,
which is in the folder. So folders are synced too, by opening them with `FileChannel` and `force`:

1. The copies, and their folder.
2. The note, its folder, `Imports` and the account's folder. Only then does the record change.
3. The record's two files, and their folder. Only then is the note marked as finished.
4. The mark, and the note's folder. Then the copies go.

If a power cut loses the mark, the next start asks, and both answers leave a whole record. The same holds when a step
fails: either the record is as it was and nothing waits, or the next start asks. The tests stop the app, and fail the
disk, at every step.

**While the question is open, the app goes on as usual.** A refresh may file the imported session under its report, and
the player may change anything. Only another import, and undoing an earlier one, have to wait. Finishing and undoing
work from the note, value by value, on the record as it is by then. They never go back to the byte copies, which would
lose what came since. The copies have two uses: telling at the start whether the import wrote anything at all, and
putting the files back when a save fails. The first is asked before anything else can write. If something did write
first, the files differ from the copies and the player is asked, which is safe with either answer.

When a folder can't be synced, the import fails before the record changes. It never goes on without.

**The last five imports of each player are kept.** A second player who signs in on the same device is never offered the
first one's, and pushes none of them out.

**Only `import-writer/` writes the whole record.** What it needs of the store is marked `@WholeRecord`, which doesn't
compile elsewhere without an opt-in. Swift's `package` says the same in the Apple app.

There is no check of the size in iCloud, as the record isn't there.

## Following the Apple app

The port follows one commit of the Apple app, named in `PORTED_FROM` at the root. Everything below reads the Apple
app at that commit, so its checkout may be on any branch. `CHRONICLE_KEEPER` says where that checkout is; the default
is `../chronicle-keeper`, beside this one.

- `scripts/port-census.sh` (`make census`) lists every Swift source at the pin with what the port has of it: a Kotlin
  file of the same name, or a reason it is left out. Tests are matched one by one, by name: the Swift test
  `readsTheFirstRow` is ported when a Kotlin test anywhere is called `readsTheFirstRow` or `reads the first row`. So
  a Swift test file whose suites belong to different parts of the port is counted suite by suite, and a test the port
  adds of its own counts for nothing. Given names (`CreditApplier`, `CreditApplierTests`, or one suite as
  `MoneyTests/RewardTablesTests`) it prints only those, names each missing test, and exits 1 while one is red: that
  is how a change shows it is done.
  - A few test names occur in two Swift suites (`savesAndFindsAFile` in `ChronicleLibraryTests` and in
    `BoonLibraryTests`). A Kotlin test of such a name stands for the Swift test whose suite or file its own file
    is named after (`BoonLibraryTest.kt` or `BoonTest.kt`), so keep those Kotlin files' names in step with the
    suites'. In a file of another name it goes to the first Swift test of that name, in the files' order.
- `port-notes.tsv` holds what the census can't work out: a source, a test file, a suite or a single test that is
  left out, with the reason; a test that comes `later`, with what it waits for; a Kotlin file with another name
  (`as:<Name>`). A row that names nothing at the pin is an error, so the list can't rot. Leaving a source out leaves
  none of its tests out: one test file can cover several sources.
- A test counts when it is written, so a green row says the tests are there. CI says they run.
- `scripts/upstream-changes.sh` fetches the Apple app and lists the commits since the pin that touch its model,
  views, tests or specs. Run it before moving the pin; moving it is a change of its own.
- Moving the pin ports nothing. It accounts for every change in between, so that the census has nothing missing at
  the new pin: a test the port already has under a name of its own gets a `left-out` row that names it; what the
  port doesn't do yet gets a `later` row with its ticket, also where the port does it and only the test is owed. A
  source's row can't say `later`, so a source that isn't ported yet is `left-out` with a reason that starts "Not
  ported yet" and names the ticket.
- `scripts/update-fixtures.sh` copies the Apple app's test data at the pin into `account/src/test/resources` and notes
  the pin beside each copy: `fixtures` (the pages and tables its tests read) and `port-vectors` (what it computes
  for its demo account: each character's progress, wealth and rewards, and who can play what). One table,
  `reward-conditions.txt`, goes to `record/`'s test fixtures, since the rules' tests read it. The port's tests
  read the same fixtures, and must arrive at the same vectors. Neither is ever edited by hand: change them
  upstream, move the pin, copy again. A change ported ahead of the pin may take the vectors its upstream commit
  changed, as they are there; `port-notes.tsv` then says which, and that the copy waits for the pin.

## The store's lane

The Apple app's `CharacterStore` and `AccountSession` are `@MainActor`: one thread reads and writes their state, and
that is what makes a refresh, the downloads after it and signing out safe to race. The port keeps "one at a time" and
gives up "the main thread":

- The store and the session run in a scope the app makes, on a lane of their own,
  `Dispatchers.IO.limitedParallelism(1)`. It runs one thing at a time, so the store's plain state needs no lock, and
  it may wait for a file: loading, each change to the settings (two files written and synced) and each boon's PDF
  would otherwise hold up Android's main thread.
- A screen calls the store's functions in that lane and never from the main thread.
- A screen reads the store only through its `StateFlow`s. The plain getters (`settings(number)`, `cover(session)`,
  `accessLinks`, `hasSheet` and the like) read nothing but flows, so they are safe from any thread; a screen that
  shows what one gives computes it again when those flows change.
- A job the store keeps (the cover pass, the boon downloads, the reward reading, the naming of sheets) is started
  through `launchKept`, which stores it before it runs. A failure inside one, a timeout included, ends that job and
  frees its place; only a job the store itself canceled ends without a word.
- Signing out ends a refresh for the screens at once. What a refresh still waiting for paizo.com reads afterward is
  dropped, and it doesn't keep the next sign-in's refresh from starting. The Apple app waits for it instead.

## Session numbers with commas

0.1.2 and earlier read a session number paizo.com writes with commas as 0, and filed what the user kept for it
under "event#0". The Apple app's fix (chronicle-keeper#195) is ported with two differences, both on purpose:

- **One save for the move.** `fileUnderFullNumbers` makes every character's change, the own move and the relinking
  of purchases on other characters, in one `updateAll`, so one `saveSettings` call. The Swift saves after each, and
  a stop between its own move and the relinks leaves purchases linked to the old sheet, which nothing retries,
  since the full key then holds data. Keep it one call when porting a later change of the Apple app's. That call is
  still two files, `wealth.json` then `settings.json`: a stop between the two leaves the correction under its old
  names. The window is two renames, and the order strands the smaller half.
- **The PDF also follows the roster** (requirement A2.4). Keep saves the PDF before the reading, so settings that
  can't be saved leave a PDF with no reading for the Swift's rule to follow.

The move runs only after a fresh read of paizo.com (`readAndSave`), never at start-up: the saved account still lists
the session at "event#0" until then.

## Income earned

The Apple app's income earned after an adventure (R5.14, chronicle-keeper 59a7ee4) is ported. Copper is a `Long`,
as for `earned`. It moves with a session's gold (`SheetTransfer`), so the move of long session numbers takes a
session whose only kept value is income. The Swift merges it per key between devices (`WealthMerge`); Android has
no sync, so that test is `later` in `port-notes.tsv`. The ledger's line is the opening line's shape (`OpeningRow`),
so the composables draw it with nothing of their own.

## The paizo.com account

The Apple app keeps the email address and password in the Keychain. Android has no such item, so the kit's
`SealedCredentialFile` (`:kit-accounts`) keeps them in one small file, `paizo-account.sealed`, in the app's no-backup
folder (`Context.noBackupFilesDir`), sealed with an AES-256 key in the Android Keystore (`:kit-accounts-android`). The
app's own part is `PaizoAccount` in `device`: the files' names, the key's alias and what the file is sealed for. None of
those may change, or everyone who updates is signed out.

- **Sealing.** AES-256-GCM with a 128-bit tag and a fresh 12-byte IV for each save, made by the cipher. The file is
  a version byte, the IV's length, the IV and the sealed bytes; the associated data names the purpose and the
  layout, so a file from elsewhere doesn't open. Both the email and the password are inside the seal, and no
  clear-text copy is ever written, temporary files included.
- **The key** never leaves the Keystore and needs no unlock by the user, so a refresh can sign in again in the
  background, as the Apple app does from the Keychain. It isn't tied to StrongBox, which not every device has.
- **A lost key** (a reset of the Keystore, a damaged or foreign file) makes `load` give no account: the user signs
  in again, and that save replaces the file. `load` never throws and never removes what it can't read.
- **Signing out** removes the file, then the key.
- **A key that no longer works.** A Keystore can keep a key it refuses to use. A save that the key refuses forgets
  it and seals with a new one, once; the file the old key sealed is the one that save replaces. Without this
  nobody could sign in again, since only signing out removes the key.
- **It is sent only through the kit's `KeptPassword`** (`PaizoAccount.password`, one for the app), which follows R9.9 of
  the Apple app's requirements. After a refusal nothing sends it until the user signs in anew, also after a restart:
  an empty file, `paizo-account.refused`, stands beside the sealed one, and paizo.com isn't even asked for its sign-in
  page. Without an answer it goes out at most twice in one run of the app, and then once more each time the user
  presses Refresh (`AccountSession.refreshAsAsked`). Only an answer with paizo.com's sign-in form, after which the
  account page still asks for a password, is a refusal; one the app can't tell counts as lost.
- **An answer about an account that has changed meanwhile** is dropped, and paizo.com's session with it. The read then
  goes on with the account kept now.
- **A typed password** is sent once for each press of Sign In, the same one too.
- **After a refusal** the status bar says so and offers Update Password, also after a restart, until paizo.com accepts
  a password (#142). The dialog asks for the password alone: `AccountSession.updatePassword` takes the email from the
  kept account, so one account's record can't come under another. The Apple app's form lets another account sign in
  there; here that is signing out first. What was read stays, and once the password is kept the account is read again
  by itself. Closing the dialog cancels the check and keeps nothing; turning the device doesn't.
- **It leaves once for each time the app sends it,** as every request does. The client is the kit's (`:kit-http`), given
  this app's user agent by `PaizoClient` in `device`. OkHttp sends one again by itself when a kept
  connection closes without an answer, after a 408 and after a 503 that says to retry at once. The client turns that
  off (`retryOnConnectionFailure(false)`, `NoRetryAfter`), so `RetryPolicy`'s count and waits are what paizo.com sees.
  Only a redirect within the same site sends it on, at most 20 times (`RedirectPolicy`). A site may close a kept
  connection without telling: the client lets an idle one go after 5 seconds, and a form follows its page at once.
- **It stays on the device.** The no-backup folder is never backed up, the app has `allowBackup="false"`, and both
  backup rule files exclude every domain from cloud backup and from transfer to a new device. A copied file
  wouldn't open anyway: the key can't leave the device it was made on.

## Apple to Android, seam by seam

| Apple | Android |
| --- | --- |
| `URLSessionHTTPClient` | OkHttp, with cookies kept in memory only |
| `KeychainCredentialStore` | A key in the Android Keystore that encrypts a small file in the app's no-backup folder; it stays on the device |
| `ChroniclePDF` (pictures into a PDF) | `ChroniclePdf`, which writes the one-page PDF itself: `PdfDocument` would store the picture without its JPEG compression |
| `OrganizedPlayCardTrimmer` (PDF boxes) | The page drawn with `PdfRenderer`, trimmed by ink as the Swift does |
| PDFKit views, Quick Look | Pages drawn by `PdfRenderer`; Open and Share hand the file to other apps; Print through `PrintManager` |
| iCloud Drive folders (`BoonLibrary`, `ChronicleLibrary`) | The same folder layout under the app's files folder |
| `@Observable` `CharacterStore`, actors | A plain class with `StateFlow`s, and a `Mutex` where the Swift has an actor |
| `UserDefaults` (folded sections, the list's sort and filters) | `SharedPreferences`, on the device only |
| Photo picker, pasteboards | Android's photo picker, `ClipboardManager` |
| SF Symbols | Material Symbols as vector drawables; the app's own symbol converted from its SVG |
| The faction emblems | This repository's own copies |
| `-demo` | A "Try the demo" button on the sign-in screen, and an intent extra for tests |

A PDF's page with a size that makes no sense is where the two apps differ. The Apple app keeps the file, says in words
that its page can't be shown, and offers Share. Android's reader turns 0 by 0 into a Letter page and a page thinner than
a point into one without a width, so this app shows a blank page. A page that is only very long or large is shown small in both.

Nothing is read from a chronicle sheet (A1.4), so the Apple app's `PDFTextLines`, `SheetReader`,
`SheetInterpreter` and what only serves them are not ported. The change that ports the sheets gives each of
them, and each of their test suites, its row in `port-notes.tsv`; until then the census counts them as missing.
A sheet is a PDF, or a photo the device's camera app hands back, and the user types its values (A2.2). What the
Apple app does with a read value (`SheetReading`, `SheetDraft`, `SheetChecker`) is ported and fed with the typed
ones.

The camera app writes the photo to a file in the cache folder (`Sheet Pictures`) that the app hands it through its
`FileProvider`, so no permission is needed; `CAMERA` must not be declared either, as Android refuses the request of
an app that declares it and hasn't been granted it. `SheetPictures` reads the photo and deletes it, `SheetPhoto`
turns it upright, cuts it to 3,072 pixels and writes a new JPEG from the pixels alone, so nothing the camera noted
(place, time, device) reaches the PDF. The PDF then goes the way of a chosen one. `TemporaryCards.sweep` deletes a
photo left by a process that ended, at the next start, unless it is less than 15 minutes old: Android may end the
app while the camera is open, and the photo's result then arrives after the start.

The app's manifest turns Android's backup off, and its extraction rules leave everything out of a transfer to a
new device (A2.3). Android's backup holds 25 MB per app and nothing above that, which chronicle sheets pass.
