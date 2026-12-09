#!/bin/sh
# Prints what the Kotlin port has of each Swift source and test file of the Apple app, at the commit in PORTED_FROM.
# With no arguments it prints everything and exits 0. With Swift base names (CreditApplier, CreditApplierTests)
# it prints only those rows and exits 1 while one is red: that is how a package proves it is done.
# Exits 2 when an argument or a row of port-notes.tsv names no Swift file at the pin, or the Apple app isn't there.
# shellcheck disable=SC2154 # root, pin and apple come from port-common.sh
set -eu
# shellcheck source=port-common.sh
. "$(dirname "$0")/port-common.sh"

wanted_count=$#
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
notes=$root/port-notes.tsv
sources_dir=Sources/ChronicleKeeperKit
tests_dir=Tests/ChronicleKeeperKitTests
modules="record screens device app"
red=0
counts="0 0 0 0 0 0"

list_swift() {
    git -C "$apple" ls-tree -r --name-only "$pin" -- "$1" | grep "$2" | sort
}

kotlin_files() {
    for module in $modules; do
        [ -d "$root/$module/src/$1" ] && find "$root/$module/src/$1" -name '*.kt'
    done
    return 0
}

note_field() {
    [ -f "$notes" ] && awk -F '\t' -v name="$1" -v field="$2" '$1 == name { print $field; exit }' "$notes"
    return 0
}

count_swift_tests() {
    git -C "$apple" show "$pin:$1" | grep -c -E '@Test([^[:alnum:]_]|$)' || true
}

count_kotlin_tests() {
    files=$(grep "/$1Test\.kt\$" "$work/kotlin-test" || true)
    [ -n "$files" ] || { echo none; return; }
    # shellcheck disable=SC2086
    cat $files | grep -c -E '@(Test|ParameterizedTest)([^[:alnum:]_]|$)' || true
}

wanted() {
    [ -s "$work/wanted" ] || return 0
    grep -qxF "$1" "$work/wanted"
}

bump() {
    counts=$(echo "$counts" | awk -v i="$1" '{ $i++; print }')
}

# Sets status, the text for a source's row, and counts it.
judge_source() {
    name=$1
    kind=$(note_field "$name" 2)
    target=$name
    case $kind in
        left-out) bump 2; status="left out: $(note_field "$name" 3)"; return ;;
        as:*) target=${kind#as:} ;;
    esac
    if grep -q "/$target\.kt\$" "$work/kotlin-main"; then
        bump 1
        status=ported
        [ "$target" = "$name" ] || status="ported as $target.kt"
    else
        bump 3
        red=1
        status=MISSING
    fi
}

# Sets swift_count, kotlin_count and status for a test file, and counts it.
judge_tests() {
    name=$1
    noted=$name
    [ -n "$(note_field "$name" 2)" ] || noted=${name%Tests}
    kind=$(note_field "$noted" 2)
    swift_count=- kotlin_count=-
    if [ "$kind" = left-out ]; then
        bump 5
        status="left out: $(note_field "$noted" 3)"
        return
    fi
    swift_count=$(count_swift_tests "$2")
    kotlin_count=$(count_kotlin_tests "${name%Tests}")
    if [ "$kotlin_count" = none ]; then
        bump 6; red=1; kotlin_count=-; status=MISSING
    elif [ "$kotlin_count" -ge "$swift_count" ]; then
        bump 4; status=ok
    else
        bump 6; red=1; status="SHORT $kotlin_count/$swift_count"
    fi
}

print_sources() {
    printf '%-34s %-14s %s\n' SOURCE FOLDER STATUS
    while read -r path; do
        name=$(basename "$path" .swift)
        wanted "$name" || continue
        judge_source "$name"
        printf '%-34s %-14s %s\n' "$name" "$(dirname "${path#"$sources_dir"/}")" "$status"
    done < "$work/sources"
}

print_tests() {
    printf '\n%-34s %-6s %-7s %s\n' TESTS SWIFT KOTLIN STATUS
    while read -r path; do
        name=$(basename "$path" .swift)
        wanted "$name" || continue
        judge_tests "$name" "$path"
        printf '%-34s %-6s %-7s %s\n' "$name" "$swift_count" "$kotlin_count" "$status"
    done < "$work/tests"
}

check_names() {
    cat "$work/sources" "$work/tests" | sed 's|.*/||; s|\.swift$||' | sort > "$work/known"
    for name in "$@"; do
        grep -qxF "$name" "$work/known" || die "Reading the arguments: no Swift file named $name at $pin"
    done
    [ -f "$notes" ] || return 0
    grep -v '^#' "$notes" | cut -f1 > "$work/noted"
    while read -r name; do
        grep -qxF "$name" "$work/known" || die "Reading port-notes.tsv: $name is no Swift file at $pin"
    done < "$work/noted"
}

list_swift "$sources_dir" '\.swift$' > "$work/sources"
list_swift "$tests_dir" 'Tests\.swift$' > "$work/tests"
kotlin_files main > "$work/kotlin-main"
kotlin_files test > "$work/kotlin-test"
check_names "$@"
: > "$work/wanted"
for name in "$@"; do echo "$name" >> "$work/wanted"; done

print_sources
print_tests
# shellcheck disable=SC2086
set -- $counts
printf '\nSources: %s ported, %s left out, %s MISSING. Tests: %s green, %s left out, %s red.\n' "$@"
[ "$wanted_count" -eq 0 ] || exit "$red"
