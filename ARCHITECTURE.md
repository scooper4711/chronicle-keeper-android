# Architecture

How Chronicle Keeper for Android is put together, read from the code at commit e369387. Details and reasons are in the [design](docs/specs/chronicle-keeper-android/design.md).

## In short

Chronicle Keeper reads a player's Organized Play record from paizo.com, works out what it adds up to, and keeps what the player adds: gold, notes, chronicle sheets. It is a port of the [Apple app](https://github.com/scooper4711/chronicle-keeper), so the rules and their names match that app's. The rules, the reading and the saving are plain Kotlin without Android. The screens' behavior is plain Kotlin too, and what draws them is thin. Everything stays on the device: there is no server and no syncing.

## Components

The app and what is outside it. **An arrow means "asks".**

```mermaid
flowchart LR
    app["Chronicle Keeper"]
    paizo["paizo.com"]
    demiplane["Demiplane"]
    others["PDF viewer, browser, printer"]
    files["App's own files"]

    app -->|"the record"| paizo
    app -->|"a portrait, on request"| demiplane
    app -->|"open, share, print"| others
    app --> files
```

The app gives other Tableside Toolkit apps nothing and takes nothing from them while it runs. It has two things from the Apple app when it is built: the rules it is ported from, and the item prices and icons, which are bundled. How they get here is described in the kit's [COOPERATION.md](https://github.com/scooper4711/tabletop-kit/blob/main/COOPERATION.md#the-android-apps).

Inside, the app is six layers. **An arrow means "is built on".**

```mermaid
flowchart TB
    draws["What draws: app, ledger-ui, sheets-ui, sign-in, controls"]
    device["What Android does: device"]
    screens["What a screen shows: screens"]
    account["Where a record comes from and is kept: account, demiplane"]
    record["What a record means: record, record-files, record-import, adventures"]
    writer["Writing an import, and undoing it: import-writer"]
    kit["Shared kit"]

    draws --> screens
    draws --> device
    screens --> account
    device --> account
    account --> record
    account --> kit
    writer --> account
    writer --> record
```

## Dependency graph

Each Gradle module and the modules it names. **An arrow means "depends on".** Test dependencies are left out.

The app's own modules:

```mermaid
flowchart TB
    app --> ledger-ui
    app --> sheets-ui
    app --> sign-in
    app --> controls
    app --> device
    app --> screens
    ledger-ui --> controls
    sheets-ui --> controls
    sheets-ui --> device
    controls --> screens
    sign-in --> screens
    screens --> demiplane
    screens --> account
    device --> account
    demiplane --> account
    account --> record
    import-writer --> account
    import-writer --> record-import
    record-import --> record-files
    record-files --> record
    record --> adventures
```

The kit's modules, which come from [tabletop-kit-android](https://github.com/scooper4711/tabletop-kit-android):

```mermaid
flowchart TB
    app --> about["kit-about-compose"]
    device --> accountsAndroid["kit-accounts-android"]
    device --> http["kit-http"]
    account --> http
    account --> accounts["kit-accounts"]
    accountsAndroid --> accounts
    accounts --> filesKit["kit-files"]
```

`bundle` isn't in the app. It is a check that runs in every build and stops one whose item prices or icons the app couldn't read. It depends on `record` and `kit-skins`. Nothing in the app depends on `import-writer`, or through it on `record-import` and `record-files`, yet: the screens of the import and the backup come later.

To make the graph again, run this in the repository's root, and again in `kit/`:

```sh
grep -E '^ *(api|implementation)\(project' */build.gradle.kts
```

## Subsystems

The names are the Apple app's. Most of them are packages of the modules `record` and `account`, not modules of their own. `record` is what a record means, and `account` is where it comes from and where it is kept.

### The rules of a record

What a record means. **An arrow means "uses".**

```mermaid
flowchart TB
    rewards["Rewards"]
    ledger["Ledger"]
    sheets["Chronicle sheets"]
    progress["Progress"]
    catalog["Adventure catalog"]

    rewards --> progress
    ledger <--> progress
    ledger <--> sheets
    sheets <--> progress
    progress <--> catalog
```

| Subsystem | Responsible for | Not for | Module | Runs |
| --- | --- | --- | --- | --- |
| Progress | Which sessions a character has, and the XP, level and reputation they add up to | Reading a page, saving | `record`: `models`, `roster`, `progress`, `rules` | Anywhere |
| Ledger | Gold, purchases, legality, access links, item prices | Drawing the ledger | `record`: `wealth` | Anywhere |
| Chronicle sheets | What a sheet says, checking it against its session, moving an early one to its session | The PDF itself | `record`: `sheets` | Anywhere |
| Rewards | What a character may claim | Claiming it: the player does that on paizo.com | `record`: `rewards` | Anywhere |
| Record files | The CSV files of an import and a backup: a record to text and back, and what can't be read | Opening a file, the archive, deciding what is taken over | `record-files` | Anywhere |
| Import | What a player's own files would change: which character, session and purchase a line means, what it waits for, and the exact values to write | Saving, asking, the words | `record-import` | Anywhere |
| Adventure catalog | The adventures of the player's sessions and "Who Can Play…?" | Which adventures exist in all | `record`: `catalog`; `adventures` | Anywhere |

They own no files and no state. Each is handed values and gives values back, which is why they run anywhere.

### Where a record comes from and is kept

Everything that reaches a site or a file. **An arrow means "calls".**

```mermaid
flowchart TB
    store["Account store"]
    paizo["Paizo client"]
    storage["Storage"]
    demo["Demo"]
    password["Kept password (kit)"]
    writer["Import writer"]

    writer --> store
    store --> paizo
    store --> storage
    store --> demo
    store --> password
    paizo --> password
```

| Subsystem | Responsible for | Not for | Owns | Module | Runs |
| --- | --- | --- | --- | --- | --- |
| Account store | Which account is shown, the record in memory, every change to it, refreshing | Rules, drawing | The state the screens watch | `account`: `store` | The store's lane |
| Paizo client | Signing in, reading the pages, pausing between requests, trying again | Keeping what it read | paizo.com's session, in memory | `account`: `networking`, `parsing`, `card` | Called in the store's lane |
| Storage | Writing files whole or not at all, refusing to replace one it can't read | What the values mean | The account's folder | `account`: `storage` | Called in the store's lane |
| Import writer | Writing an import into the record all at once, keeping what undoes the last five, and finishing one that was cut short | What a line means, asking the player | The `Imports` folder | `import-writer` | The store's lane |
| Demo | A made-up account for trying the app | Anything real | Nothing | `account`: `demo` | Called in the store's lane |

**The store's lane** is one thread's worth of work at a time, never Android's main thread. That is what makes a refresh, a download and signing out safe beside each other.

`catalog` also holds a search on Warhorn and a finder for covers. Both are ported and tested, and nothing in the app starts them yet.

### Portraits from Demiplane

The one other site the app reads. **An arrow means "calls".**

```mermaid
flowchart TB
    button["Portrait button"] --> reader["DemiplanePortrait (screens)"]
    reader --> source["DemiplanePortraitSource (demiplane)"]
    source --> client["HTTP client of its own"]
    reader --> storage["Portrait store"]
```

It is asked only when the player taps the button. Its client is separate from paizo.com's, so neither site sees the other's session.

### The screens

What the player sees and does. **An arrow means "calls".**

```mermaid
flowchart TB
    compose["Composables: app, ledger-ui, sheets-ui, sign-in"]
    appScreen["AppScreen"]
    browser["BrowserScreen and its pages"]
    signIn["SignInScreen, PasswordScreen"]
    lane["SessionLane"]
    store["Account store"]

    compose --> appScreen
    appScreen --> browser
    appScreen --> signIn
    browser --> lane
    signIn --> lane
    lane --> store
```

| Subsystem | Responsible for | Not for | Owns | Module | Runs |
| --- | --- | --- | --- | --- | --- |
| Screens | What each screen shows, what a tap does, drafts of what is being typed | Drawing, rules | Screen state, for the app's whole run | `screens` | Called from the main thread, works in the store's lane |
| Ledger screens | Drawing the ledger, the purchase editor, Sell Inventory | What a line says | Nothing | `ledger-ui` | Main thread |
| Sheet screens | Drawing a chronicle sheet, its menu and its typed values, and every PDF the app shows; opening, sharing and printing a file | What a sheet says | Nothing | `sheets-ui` | Main thread |
| Controls | Small parts that several screens draw with: a section that folds, a typed field, text styles, reading a picked file | Anything of one screen only | The folded sections | `controls` | Main thread, a picked file off it |
| Sign-in | Drawing the sign-in screen and Update Password | Sending the password | Nothing | `sign-in` | Main thread |
| App | Everything else that is drawn, and joining the parts together at the start | Logic | The list's sort and filters | `app` | Main thread |
| Device | What only Android can do: the Keystore, drawing, trimming and writing PDFs, scaling a picture, making the HTTP clients | Deciding when | Temporary card files | `device` | Off the main thread, by the caller |

## How data moves

### A refresh

What happens when the player taps Refresh. **An arrow is a call, a dotted arrow its answer.**

```mermaid
sequenceDiagram
    participant S as Screen
    participant A as Account store
    participant P as Paizo client
    participant F as Storage

    S->>A: refresh
    A->>P: fetchAccount
    P-->>A: characters, sessions, boons
    A->>F: save account.json
    A-->>S: new state to show
    A->>P: ID card
    A->>F: save card.pdf
    Note over A,F: Missing boon PDFs follow one by one
```

If reading fails, the saved record stays as it was and the reason is shown. If the player signs out meanwhile, what arrives is dropped.

### A change by the player

What happens when the player enters gold or a note.

```mermaid
sequenceDiagram
    participant S as Screen
    participant A as Account store
    participant F as Storage

    S->>A: update a character's settings
    A->>F: can both files be read?
    A->>F: write wealth.json, then settings.json
    A-->>S: new state to show
```

If either file can't be read, neither is written, and the player is told. A refresh never writes these two files.

## Rules that hold it together

- **Logic never goes in a composable.** It goes in `adventures`, `record`, `record-files`, `record-import`, `account`, `import-writer`, `screens` or `demiplane`, where it is tested without a device.
- **`record`, `record-files`, `record-import`, `account`, `import-writer`, `screens`, `demiplane` and `adventures` never import Android.** What they need from it is handed in.
- **`record` never imports `account`,** and its tests don't either. So a rule can't reach the network or a file by accident.
- **`ledger-ui`, `sheets-ui`, `sign-in` and `controls` never import `app`,** and none of the first three imports another. What they need from it is handed in.
- **`sheets-ui` and `controls` hold what is drawn and what hands a file to Android.** What decides something (a rule, a number, a choice) goes in `screens`, which is measured. Neither gets a new file without a composable unless it talks to Android and has a test.
- **A screen reaches the store only through `SessionLane`,** and reads it only through its flows.
- **`adventures` never imports `record`.** It knows nothing of a player.
- **Every saved JSON file goes through one format,** `SavedFormat`, which refuses what it doesn't know rather than losing it.
- **The kept password is sent only through the kit's `KeptPassword`,** which stops after a refusal.

## What is stored where

Nobody but this app reads any of it. An older version may, after a downgrade, which is why a new field is left out of the file while it is empty.

| What | Where | Owner | On signing out |
| --- | --- | --- | --- |
| Characters, sessions, boons as last read | `Account/account.json` | Storage | Removed |
| ID card | `Account/card.pdf` | Storage | Removed |
| Notes, corrections, sheet readings | `Account/settings.json` | Storage | Stays |
| Gold and purchases | `Account/wealth.json` | Storage | Stays |
| Reward lists, the same for everyone | `Account/rewards.json` | Storage | Stays |
| Chronicle sheets and character sheets | `Account/Chronicles/` | Storage | Stays |
| Boon PDFs | `Account/Boons/` | Storage | Stays |
| Portraits | `Account/Portraits/` | Storage | Stays |
| Email address and password | A sealed file in the no-backup folder, its key in the Android Keystore | Kit's accounts, named in `device` | Removed |
| Whether paizo.com refused the password | An empty file beside it | Kit's accounts | Removed |
| Sort, filters, folded sections | The app's preferences | App | Stays |
| The demo's files | The cache folder | Demo | Not the player's |

`Account/` is in the app's own files folder. Android's backup is off, so none of this leaves the device.

## How it differs from the Apple app

- **No syncing.** The Apple app syncs through iCloud, which Android doesn't have. The saved files are this app's own format and never travel between the two.
- **The store has a lane of its own.** On Apple it runs on the main thread. Here saving would hold up the screen, so it runs beside it.
- **The password is in a sealed file,** since Android has no Keychain.
- **A sheet's values are typed.** The Apple app can read them from a PDF or a scan.
- **`screens` is a module.** SwiftUI keeps that state in its views. Here it is apart, so it can be tested without a device.
- **`demiplane` is a module.** In the Apple app it is one file in `ChronicleKeeperKit`.
- **No covers and no search for published adventures yet,** no one-time notice about levels, and no painted look.

## Where it should go

- **New screens go in modules of their own,** as `ledger-ui`, `sheets-ui` and `sign-in` did. A module holds at most 5,000 lines of code, and `app` has been near that before.
- **Package names stayed when `account` was cut out of `record`,** so that the move could be reviewed as a move. Three packages lie in both modules: `catalog`, `parsing` and `storage`.
