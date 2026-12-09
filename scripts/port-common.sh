# shellcheck shell=sh
# Shared by port-census.sh, upstream-changes.sh and update-fixtures.sh: finds the Apple app and the commit
# the port follows. Source it; it sets root, pin and apple, or stops the script with exit status 2.

root=$(cd "$(dirname "$0")/.." && pwd)

die() {
    echo "$1" >&2
    exit 2
}

[ -f "$root/PORTED_FROM" ] || die "Reading the pin: $root/PORTED_FROM is missing"
pin=$(tr -d ' \n' < "$root/PORTED_FROM")
[ -n "$pin" ] || die "Reading the pin: $root/PORTED_FROM is empty"

apple=${CHRONICLE_KEEPER:-$root/../chronicle-keeper}
git -C "$apple" rev-parse --git-dir >/dev/null 2>&1 ||
    die "Finding the Apple app: $apple is not a git repository (set CHRONICLE_KEEPER)"
git -C "$apple" cat-file -e "$pin^{commit}" 2>/dev/null ||
    die "Finding the pin: $apple has no commit $pin (fetch it: git -C $apple fetch origin)"
