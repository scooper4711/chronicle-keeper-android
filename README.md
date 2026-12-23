# Chronicle Keeper for Android

[![CI](https://github.com/scooper4711/chronicle-keeper-android/actions/workflows/ci.yml/badge.svg)](https://github.com/scooper4711/chronicle-keeper-android/actions/workflows/ci.yml)
[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=scooper4711_chronicle-keeper-android&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=scooper4711_chronicle-keeper-android)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=scooper4711_chronicle-keeper-android&metric=coverage)](https://sonarcloud.io/summary/new_code?id=scooper4711_chronicle-keeper-android)
[![GitHub Release](https://img.shields.io/github/v/release/scooper4711/chronicle-keeper-android)](https://github.com/scooper4711/chronicle-keeper-android/releases)
[![GitHub Downloads](https://img.shields.io/github/downloads/scooper4711/chronicle-keeper-android/total)](https://github.com/scooper4711/chronicle-keeper-android/releases)
[![Platforms](https://img.shields.io/badge/platforms-Android%2010%2B%20%28phones%20%7C%20tablets%29-informational)](./app/build.gradle.kts)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](./LICENSE)

Paizo's My Organized Play page lists your characters, but it doesn't show their XP or level, hides each character's
sessions behind "Show Sessions" links, and doesn't help with slow track.
[Chronicle Keeper](https://github.com/scooper4711/chronicle-keeper) keeps that record on the Mac, the iPad and the
iPhone. This repository is the same app for Android phones and tablets.

**Install it** from the [releases page](https://github.com/scooper4711/chronicle-keeper-android/releases): download the
`.apk` on your phone or tablet and open it (Android asks you to allow installs from your browser once). It is a first
version: it reads your record and keeps your gold, notes and chronicle sheets, without the painted look of the Apple
apps yet. Updates come the same way, signed with the same key.

The app is unofficial, free and open source, and reads only your own account.

## Building

```sh
git submodule update --init   # tabletop-kit-android, in kit/
brew install openjdk@21
brew install --cask android-commandlinetools
sdkmanager "platform-tools" "platforms;android-37.2"

make test   # the record's and the screens' unit tests, on this Mac
make check  # what CI runs: tests, coverage, code limits, Lint and a debug and a release build
make limits # the code limits alone: the Swift apps' SwiftLint limits, through detekt
make code-lines # each module's size: 5,000 lines of code at most, or its ceiling in code-lines.tsv
make hooks  # run make limits before each commit that has Kotlin in it
make app    # build the debug APK
```

### Item prices and icons

Item prices, their licenses and the item icons come from Chronicle Keeper's private bundle, since the icons are
licensed art; none of it is in this repository. Without it a build has the made-up items of `bundle/sample`. With a
bundle's folder at hand, name it with `-PchronicleKeeper=<path>`. `:bundle:checkBundle` runs in every build and stops
one whose bundle the app can't read, or a signed one with the sample.

## Licenses

Chronicle Keeper for Android is under the [MIT License](LICENSE).

## Community Use Policy

> Chronicle Keeper uses trademarks and/or copyrights owned by Paizo Inc.,
> used under Paizo's Community Use Policy
> ([paizo.com/licenses/communityuse](https://paizo.com/licenses/communityuse)).
> We are expressly prohibited from charging you to use or access this content.
> Chronicle Keeper is not published, endorsed, or specifically approved by
> Paizo. For more information about Paizo Inc. and Paizo products, visit
> [paizo.com](https://paizo.com).
