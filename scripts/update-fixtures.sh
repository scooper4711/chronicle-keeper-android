#!/bin/sh
# Copies the Apple app's test data, as it was at the commit in PORTED_FROM, into account/src/test/resources, and notes
# the commit beside each copy:
#   fixtures/      the pages and tables the Apple app's tests read; the reward conditions go to record's test fixtures,
#                  since the rules' tests read them
#   port-vectors/  what the Apple app computes for its demo account, which the port must compute too
# The old copies are removed first, so a file deleted upstream goes away.
# Neither is ever edited here: change them in the Apple app, move the pin, and run this again.
# shellcheck disable=SC2154 # root, pin and apple come from port-common.sh
set -eu
# shellcheck source=port-common.sh
. "$(dirname "$0")/port-common.sh"

resources=$root/account/src/test/resources
record_fixtures=$root/record/src/testFixtures/resources/fixtures

main() {
    copy Tests/ChronicleKeeperKitTests/Fixtures fixtures
    mkdir -p "$record_fixtures"
    mv "$resources/fixtures/reward-conditions.txt" "$record_fixtures/"
    cp "$resources/fixtures/PORTED_FROM" "$record_fixtures/"
    copy Tests/PortVectors port-vectors
}

# copy <folder in the Apple app> <folder under the test resources>
copy() {
    target=$resources/$2
    depth=$(echo "$1" | awk -F/ '{ print NF }')
    git -C "$apple" cat-file -e "$pin:$1" 2>/dev/null || die "Copying $2: $1 doesn't exist at $pin"
    rm -rf "$target"
    mkdir -p "$target"
    git -C "$apple" archive "$pin" "$1" | tar -x -f - -C "$target" --strip-components="$depth"
    echo "$pin" > "$target/PORTED_FROM"
    count=$(find "$target" -type f | wc -l | tr -d ' ')
    echo "Copied $count files from $pin into account/src/test/resources/$2"
}

main
