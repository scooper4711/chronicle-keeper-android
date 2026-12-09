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
- A1.3 R3.3's portrait from Demiplane. Only the link is kept at first; the portrait is added if someone asks, since
  it means reading another website.
- A1.4 R1.8's scan of a paper sheet and R1.10's reading of handwriting. Apple's text recognition and document
  scanner have no drop-in equal on Android. They are the last things to be done, and only if they prove feasible.
- A1.5 The Mac's menus, windows and sandbox.
- A1.6 The iCloud glue that serves R4.2: the settings sync, the settings record, the iCloud document library and its
  watcher, and the sync state file. The pure merging of settings and wealth is ported anyway, since any later sync or
  import needs it.

## A2 Android's own

- A2.1 The app runs on Android 10 (API 29) and later, on phones and tablets.
