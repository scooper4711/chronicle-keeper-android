#!/bin/sh
# Copies the samples of the backup and import files from the Apple app into record-files/src/test/resources, as they
# were at the commit given, and notes that commit beside them: both apps write and read the same files.
# They have a pin of their own, since the format is newer than the commit in PORTED_FROM.
# Never edit them here: change them in the Apple app, and run this again with its merge commit.
# Usage: scripts/update-record-samples.sh <commit>
# shellcheck disable=SC2154 # root and apple come from port-common.sh
set -eu
# shellcheck source=port-common.sh
. "$(dirname "$0")/port-common.sh"

samples=Tests/RecordFileSamples
target=$root/record-files/src/test/resources/record-file-samples

[ $# -eq 1 ] || die "Copying the samples: give the Apple app's commit"
commit=$(git -C "$apple" rev-parse --verify --quiet "$1^{commit}") || die "Copying the samples: $apple has no commit $1"
git -C "$apple" cat-file -e "$commit:$samples" 2>/dev/null || die "Copying the samples: $samples isn't in $commit"

rm -rf "$target"
mkdir -p "$target"
git -C "$apple" archive "$commit" "$samples" | tar -x -f - -C "$target" --strip-components=2
echo "$commit" > "$target/PORTED_FROM"
echo "Copied $(find "$target" -type f | wc -l | tr -d ' ') files from $commit"
