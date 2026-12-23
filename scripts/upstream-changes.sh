#!/bin/sh
# Lists the commits of the Apple app since the commit in PORTED_FROM that touch what the port follows: the model, the
# views, the tests and the specs. Oldest first, with the files each touched. Run it before moving the pin.
# It fetches origin in the Apple app's repository, which changes no branch and no file there.
# shellcheck disable=SC2154 # root, pin and apple come from port-common.sh
set -eu
# shellcheck source=port-common.sh
. "$(dirname "$0")/port-common.sh"

folders="Sources/ChronicleKeeperKit Sources/ChronicleKeeperUI Sources/ChronicleKeeperLedgerUI"
folders="$folders Tests/ChronicleKeeperKitTests Tests/PortVectors docs/specs"
short=$(git -C "$apple" rev-parse --short "$pin")

git -C "$apple" fetch -q origin || die "Fetching origin in the Apple app failed"
# shellcheck disable=SC2086
log=$(git -C "$apple" log --reverse --format='commit %h %ad %s' --date=short --name-only \
    "$pin..origin/main" -- $folders)

if [ -z "$log" ]; then
    echo "Nothing to port since $short"
    exit 0
fi
echo "$log" | awk '/^commit / { print ""; sub(/^commit /, ""); print; next } NF { print "    " $0 }' | sed 1d
