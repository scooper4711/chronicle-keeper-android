#!/bin/sh
# Copies the Apple app's table of published adventures, and the cases both apps' level rules must pass, from one
# commit of the Apple app, and writes that commit and the table's checksum to adventures.pin:
#   scripts/update-adventures.sh <commit>
# The table changes with Warhorn's catalog and not with the port, so it has a pin of its own beside PORTED_FROM.
# Neither file is ever edited here: change them in the Apple app and run this again.
set -eu

root=$(cd "$(dirname "$0")/.." && pwd)
apple=${CHRONICLE_KEEPER:-$root/../chronicle-keeper}
apple_table=Sources/PublishedAdventures/Resources/adventures.json
apple_cases=Tests/PortVectors/adventure-levels.json
table=adventures/src/main/resources/adventures.json
cases=record/src/test/resources/adventures/adventure-levels.json

die() {
    echo "$1" >&2
    exit 2
}

[ $# -eq 1 ] || die "Usage: scripts/update-adventures.sh <commit of the Apple app>"
commit=$(git -C "$apple" rev-parse --verify --quiet "$1^{commit}") ||
    die "Finding the commit: $apple has no commit $1 (set CHRONICLE_KEEPER, or fetch it)"
# Both are looked for before either is written, so that a wrong commit changes nothing here.
for file in "$apple_table" "$apple_cases"; do
    git -C "$apple" cat-file -e "$commit:$file" 2>/dev/null || die "Copying $file: it doesn't exist at $commit"
done

mkdir -p "$(dirname "$root/$table")" "$(dirname "$root/$cases")"
git -C "$apple" show "$commit:$apple_table" > "$root/$table"
git -C "$apple" show "$commit:$apple_cases" > "$root/$cases"
sum=$(shasum -a 256 "$root/$table" | cut -d ' ' -f 1)
printf 'commit=%s\nsha256=%s\n' "$commit" "$sum" > "$root/adventures.pin"
echo "Copied the table ($(grep -c '"campaign"' "$root/$table") adventures) and its cases from $commit"
