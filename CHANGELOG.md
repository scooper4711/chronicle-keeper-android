# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- Take a picture of a paper chronicle sheet: Take a Picture… is beside Attach PDF…, for an adventure in the list and
  under Add Chronicle…. The picture is kept as the adventure's sheet, and you type its values
- Every adventure shows its Chronicle number. The app counts them, and an adventure's page lets you type the number on
  your Chronicle; the count goes on from there. When you played more than once in a day, the numbers you typed decide
  which adventure counts first, which can change a character's level

### Changed
- Gold & Purchases says what an adventure's level means: "Played at level 3, reached level 4" instead of "Level 4"

### Fixed
- Who Can Play…? lists scenarios in the order of their numbers, however paizo.com writes their titles: some came
  after all the others
- A PDF with an impossibly tall page could close the app. Now the page is shown small

## [0.7.0] - 2026-12-27

### Added
- A character with a Demiplane link can take its portrait from there: Use Demiplane Portrait in the portrait's menu, or
  Use Portrait from Demiplane under the link. The app asks Demiplane only when you choose it

### Changed
- On an adventure's page, Track, Played As and Applies are buttons, so it shows that they can be changed

### Fixed
- At the largest font sizes, the list of characters shows each name in full, under the portrait, and is wider on a
  tablet, instead of cutting names to a few letters. On a character's page the name goes under the portrait too

[0.7.0]: https://github.com/scooper4711/chronicle-keeper-android/releases/tag/v0.7.0

## [0.6.0] - 2026-12-26

### Added
- The sign-in screen opens About, so the privacy policy can be read before a password is typed
- After paizo.com has refused your password, the bar at the bottom says so until you have given a new one, and Update
  Password asks for it. You no longer have to sign out, so your characters stay while it is checked

### Changed
- The app has its real icon, the same as on iPhone and iPad: a character sheet with a hooded adventurer and a gold
  badge. The plain sheet with a check mark was a stand-in
- Adventures that paizo.com gives no description for now have their levels, as they ship with the app. A chronicle
  played below them is then held until the character reaches them, as the Guide to Organized Play says, so a
  character's level or XP can change. The app lists those sessions once, and each one opens its page
- A chronicle sheet you added before paizo.com lists its session is held the same way: the app now knows the levels of
  its adventure from the number alone
- The Chronicle of a level 3 or 5 pregen given to a 1st-level character can be held until that level in every
  adventure, also in one for 1st level: choose it under Applies on the session's page

### Fixed
- An amount or a character sheet's link typed without pressing Done is kept when you leave the app and swipe it away
- The license notices list each book under its own license, and two remastered books that were missing

[0.6.0]: https://github.com/scooper4711/chronicle-keeper-android/releases/tag/v0.6.0

## [0.5.1] - 2026-12-25

### Fixed
- The license notices show the right credits

[0.5.1]: https://github.com/scooper4711/chronicle-keeper-android/releases/tag/v0.5.1

## [0.5.0] - 2026-12-24

### Added
- A session that waits because it was played below its adventure's levels can count from when it was played: choose
  When Played under Applies on its page. The page and the character's list then say that it counts below its levels

### Changed
- Played As offers only levels 1, 3 and 5, as there are no other pregens, and an adventure above those levels doesn't
  have it. Another level you chose before still counts until you pick a new one

### Fixed
- Played As is offered also when paizo.com doesn't say which levels an adventure is for

[0.5.0]: https://github.com/scooper4711/chronicle-keeper-android/releases/tag/v0.5.0

## [0.4.0] - 2026-12-24

### Added
- About Chronicle Keeper shows the app's version and build
- "Tap to copy your ID" stands under the Organized Play card, which copied the number before without saying so

### Changed
- After paizo.com has refused the kept password, the app doesn't send it again until you sign in anew, also not after a
  restart, and says so. A row of refused sign-ins could lock the account
- When paizo.com doesn't answer the sign-in, the app sends the kept password at most twice by itself, and then once for
  each Refresh
- When paizo.com refuses a password you type, or its answer gets lost, the app doesn't send it again until you press
  Sign In

### Fixed
- When paizo.com closes the connection, the app no longer says that you are not connected to the internet, but that
  paizo.com didn't answer

[0.4.0]: https://github.com/scooper4711/chronicle-keeper-android/releases/tag/v0.4.0

## [0.3.2] - 2026-12-24

### Fixed
- When paizo.com refuses the kept password, a refresh sends it once instead of twice. When paizo.com doesn't answer a
  sign-in or hangs up, the app tries once more and no more often; before, it could send the password many times over.
  A row of refused sign-ins could lock the account
- When paizo.com stumbles, a page is asked for at most five more times, each after a longer wait. Before, some of those
  tries were doubled without a wait

[0.3.2]: https://github.com/scooper4711/chronicle-keeper-android/releases/tag/v0.3.2

## [0.3.0] - 2026-12-23

### Added
- The character list can be searched by name or number, sorted by number, name, level or last played, and narrowed
  to some games or levels; the sort and filters are kept on the device, and "Show All Characters" brings everyone
  back. As in Chronicle Keeper on the Mac, iPad and iPhone
- A session's page has "Played As": the character, or a pregen of one of the adventure's levels. A pregen's
  Chronicle waits until the character reaches the pregen's level, as the Guide to Organized Play says, and applies at
  once to a 1st-level character, with gold as if at 1st level. As in Chronicle Keeper on the Mac, iPad and iPhone
- GM credit or a pregen's Chronicle given to a 1st-level character below the adventure's levels has "Applies" on its
  session's page: now, with gold as if at 1st level, or held until the character reaches the adventure, as the
  Guide to Organized Play allows. As in Chronicle Keeper on the Mac, iPad and iPhone
- Typing a purchase's name suggests Pathfinder and Starfinder items; picking one fills in its price, level and rarity,
  and items have their own icons. As in Chronicle Keeper on the Mac, iPad and iPhone
- "About Chronicle Keeper" in the Account menu: Paizo's notices, the credits, the licenses of the item data, and links
  to the privacy policy, for reaching the author and for leaving a tip on Ko-fi

### Changed
- Starfinder Society's first season is shown from its code like every other adventure ("#1-10: …"), not as
  paizo.com writes it out ("Starfinder Society Scenario #1-10: …")

### Fixed
- At the largest font sizes on a phone, nothing breaks up letter by letter anymore: a section's button or balance goes
  under its title, a purchase's level under its name, each faction gets a line of its own, and an item's price in
  Sell Inventory goes under its name. As in Chronicle Keeper on the Mac, iPad and iPhone
- A long adventure title no longer pushes the button for its Chronicle Sheet off the screen
- The rarity of a purchase you type yourself is chosen from chips that wrap, instead of a row of buttons that broke up
  "Uncommon" on a phone
- "Read 3 minutes ago" is shown whole in the demo on a narrow phone, and so is "Leave the Demo" with a large font
- An open Sell Inventory list stays open, with what you ticked, when turning the device changes the page's layout
- A Chronicle the Guide to Organized Play holds until the character reaches the adventure's levels no longer says
  "4 lost" and "0/12" while it waits: it says "not counted yet", its progress is a dash, and its page says which
  level it waits for. As in Chronicle Keeper on the Mac, iPad and iPhone
- A folded section of a character's page stays folded when the page changes between its narrow and wide layout, for
  every character and after the app is started again, as in Chronicle Keeper on the Mac, iPad and iPhone; its title
  is a heading for TalkBack
- "Try the Demo Account" waits while a sign-in is under way: tapped then, the demo opened and the sign-in, when
  paizo.com answered, kept the password and left the demo
- A purchase linked to a sheet that isn't reported yet now follows it to its session in the same save, so the app
  stopping at that moment can no longer leave the purchase linked to nothing
- When paizo.com moves a session to another character, the reading, gold, correction and Replay kept for it are
  saved in one step, so the app stopping during the move can no longer lose them

[0.3.0]: https://github.com/scooper4711/chronicle-keeper-android/releases/tag/v0.3.0

## [0.2.0] - 2026-12-21

### Added
- Gold & Purchases has an "Income earned" line under each adventure's gold, for income earned after the session
  that isn't on the chronicle sheet, such as Earn Income in downtime, as in Chronicle Keeper on the Mac, iPad and
  iPhone
- The Reputation section folds away to one line of faction codes, such as "EA 12 · GA 4 · Fame 56", as paizo.com's
  session reporting form writes them; a screen reader says the factions' full names. As in Chronicle Keeper on the
  Mac, iPad and iPhone

### Fixed
- A boon no longer shows "×4" when it was bought for four characters: paizo.com counts the whole account there,
  not the character
- Who Can Play…? says "No Adventures Yet" when nothing was searched and there are no sessions, instead of "No
  Results"
- An amount typed in credits, such as "5 cr", is no longer taken as gold pieces in a Pathfinder ledger
- Signing out when the password can't be removed from the device keeps you signed in and says why, instead of
  saying you're signed out while the password stays

[0.2.0]: https://github.com/scooper4711/chronicle-keeper-android/releases/tag/v0.2.0

## [0.1.3] - 2026-12-21

### Fixed
- A file named "..pdf" is no longer taken for a character sheet, as in Chronicle Keeper on the Mac, iPad and iPhone
- A session whose number paizo.com writes with commas, such as 1,234,567, keeps its own number instead of being read
  as session 0, and what you kept for it, its chronicle sheet included, moves along with it. If two of a
  character's sessions in the same event both have such numbers, what you kept for them was shared between the two
  and can't be told apart: nothing of it is deleted, but it isn't shown any more, so add the sheet and its values
  again to the right session

[0.1.3]: https://github.com/scooper4711/chronicle-keeper-android/releases/tag/v0.1.3

## [0.1.2] - 2026-12-19

### Fixed
- A refresh no longer stops on Adventure Card Guild sessions or card game scenarios listed by their code alone

[0.1.2]: https://github.com/scooper4711/chronicle-keeper-android/releases/tag/v0.1.2

## [0.1.1] - 2026-12-19

### Fixed
- A refresh no longer stops when an account also has Adventure Card Society sessions, which the app doesn't show

[0.1.1]: https://github.com/scooper4711/chronicle-keeper-android/releases/tag/v0.1.1

## [0.1.0] - 2026-12-19

### Added
- Sign in with your paizo.com account and see each character's level, XP, reputation and sessions, with slow track and
  starting levels, as Chronicle Keeper shows them on the Mac, iPad and iPhone
- Your boons and Organized Play ID card, "Who Can Play...?", notes and portraits
- A gold ledger for each character, and the free rewards that are ready to claim
- Attach a chronicle sheet's PDF and type in its values
- A demo account to look around without signing in

[0.1.0]: https://github.com/scooper4711/chronicle-keeper-android/releases/tag/v0.1.0

