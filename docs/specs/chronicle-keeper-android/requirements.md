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
- A1.3 R3.3's portrait from Demiplane. Only the link to the character sheet is kept, so the app reads no third
  website. The portrait can come later.
- A1.4 R1.8's document scanner and R1.10's text recognition, handwriting included. Nothing is recognized in a
  picture: a paper sheet is handled as A2.2 says.
- A1.5 The Mac's menus, windows and sandbox.
- A1.6 The iCloud glue that serves R4.2: the settings sync, the settings record, the iCloud document library and its
  watcher, and the sync state file. The pure merging of settings and wealth is ported anyway, since any later sync or
  import needs it.

## A2 Android's own

- A2.1 The app runs on Android 10 (API 29) and later, on phones and tablets.
- A2.2 A paper chronicle sheet is a picture: the user takes one with the device's camera app, and it is kept as the
  session's sheet the way an attached PDF is (R1.8). The confirmation screen (R1.11) shows the picture, which the
  user can zoom and turn, with the fields for the character number, the XP and the gold or credits empty for the
  user to fill in. From there on a typed value is treated as a read one is: the same warnings (R1.12), the same
  use in XP and the ledger (R2.11, R5.11). The app asks for no camera permission.
