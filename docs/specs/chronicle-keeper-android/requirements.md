# Chronicle Keeper for Android: requirements

Chronicle Keeper for Android does what [Chronicle Keeper](https://github.com/scooper4711/chronicle-keeper) does on the
Mac, the iPad and the iPhone. Chronicle Keeper's own requirements
([`docs/specs/chronicle-keeper/requirements.md`](https://github.com/scooper4711/chronicle-keeper/blob/main/docs/specs/chronicle-keeper/requirements.md))
are the reference: a number such as R4.2 below is a requirement there. This document lists only where Android
differs.

## A1 Left out

- A1.1 R4.2, sync between devices. It is built on iCloud, and Android has no equivalent that needs no sign-in with a
  Google account and Play services.
- A1.2 R1.13, dropping a PDF on a session. It is how the Mac, and the iPad with the Files app, work. It may come
  later.
- A1.3 (Nothing any more: R3.3's portrait from Demiplane is ported, see A2.5.)
- A1.4 R1.8's document scanner and all of R1.10, the reading of a chronicle sheet: neither a PDF's own text nor
  the text in a picture is read. The user types a sheet's values, as A2.2 says.
- A1.5 The Mac's menus, windows and sandbox.
- A1.6 The iCloud glue that serves R4.2: the settings sync, the settings record, the iCloud document library and its
  watcher, and the sync state file. The merging of two devices' settings and wealth is left out with it; a later sync
  needs it.

## A2 Android's own

- A2.1 The app runs on Android 10 (API 29) and later, on phones and tablets.
- A2.2 A chronicle sheet is a PDF the user attaches, or a picture of a paper sheet that the user takes with the
  device's camera app; both are kept as the session's sheet (R1.8). The confirmation screen (R1.11) shows the
  sheet, which the user can zoom and turn, with the fields for the character number, the XP and the gold or
  credits empty for the user to fill in. From there on a typed value is treated as a read one is in the Apple
  app: the same warnings (R1.12), the same use in XP and the ledger (R2.11, R5.11). The app asks for no camera
  permission. No adventure number is typed for a session paizo.com reported, so the adventure warning applies
  only to a sheet added ahead of its report, whose scenario number is typed. No event code is known either, so
  a waiting sheet is matched to the oldest session of its adventure. A reading made this way has the source
  "typed". The Apple app's ways of reading a sheet are left out: the text in a PDF, text recognition on a picture,
  the labels and boxes of each sheet format, the places where values were found (for marking them on the page)
  and turning a page to read it again.
- A2.3 What the user keeps in the app stays on the one device: the app takes no part in Android's backup to the
  user's account, nor in its transfer to a new device. An export of everything to one file, and its import, may
  come later.
- A2.4 R1.16's session number with commas: what 0.1.2 and earlier kept under the event and 0 moves to the full number
  as in the Apple app, and only after a refresh has read paizo.com. Its sheet's PDF follows its reading, as there,
  and also follows when the user's data names nothing for it but the character's list names the session clearly (no
  session listed at 0 any more, exactly one of 1,000 or more in that event). On Android a PDF can be kept with no
  values, when the settings couldn't be saved at Keep, and such a PDF has no reading to follow. A reading still kept
  under 0 keeps its PDF, and nothing moves while the settings can't be read.
- A2.5 R3.3's portrait from Demiplane is read only when the user chooses it: the sheet's page, then its picture, each
  asked for once. The address of each is checked before it is asked and after it answered, and the client is not
  paizo.com's, so no cookie or account goes along. What goes wrong names Demiplane. The demo account doesn't offer
  it, since it contacts no one.
- A2.6 R2.15's Chronicle numbers are as in the Apple app. The table has its six columns from 648 dp (R12.11's 610
  points); narrower, the line under the title starts with the number. The keyboard for the number has digits only.
  A number that is refused is said aloud by TalkBack, since the cursor has left the field by then. Once a number is
  typed, versions up to 0.7.0 can't read the ledger: they say so and leave the file as it is, until every number is
  emptied again or the app is updated.
- A2.7 The notice about new levels is a page over the browser, where the Apple app has a sheet. A session in it opens
  its own page in the browser, and closing that page returns to the list, brought up to date with what the user chose.
  Going to another character instead ends the notice, as Done and Back do. It comes once on each device, to a user
  whose account the app had read before it started; a new install, also on a new phone, never shows it. The app's
  preferences keep that it was on the screen, or that there was nothing to list. While the user's own settings can't
  be read it waits for another start.
