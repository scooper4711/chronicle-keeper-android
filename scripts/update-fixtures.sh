#!/bin/sh
# Copies the Apple app's test fixtures, as they were at the commit in PORTED_FROM, into
# record/src/test/resources/fixtures, and notes the commit beside them. The old copy is removed first, so a fixture
# deleted upstream goes away.
# Fixtures are never edited here: change them in the Apple app, move the pin, and run this again.
# shellcheck disable=SC2154 # root, pin and apple come from port-common.sh
set -eu
# shellcheck source=port-common.sh
. "$(dirname "$0")/port-common.sh"

source_folder=Tests/ChronicleKeeperKitTests/Fixtures
target=$root/record/src/test/resources/fixtures

git -C "$apple" cat-file -e "$pin:$source_folder" 2>/dev/null ||
    die "Copying fixtures: $source_folder doesn't exist at $pin"
rm -rf "$target"
mkdir -p "$target"
git -C "$apple" archive "$pin" "$source_folder" | tar -x -f - -C "$target" --strip-components=3
echo "$pin" > "$target/PORTED_FROM"
count=$(find "$target" -type f | wc -l | tr -d ' ')
echo "Copied $count files from $pin into record/src/test/resources/fixtures"
