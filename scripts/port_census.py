#!/usr/bin/env python3
"""What the Kotlin port has of the Apple app, at the commit in PORTED_FROM.

Sources are matched by file name. Tests are matched by name, one by one: a Swift test `readsTheFirstRow` is
ported when a Kotlin test anywhere in the modules is called `readsTheFirstRow` or `reads the first row`. So a
Swift test file whose suites belong to different parts of the port is counted suite by suite, and a test the
port adds of its own counts for nothing.

With no arguments it prints everything and exits 0. Given names (a Swift source, a test file, or
TestFile/Suite) it prints only those rows, names each missing test, and exits 1 while one is red.
Exits 2 when an argument or a row of port-notes.tsv names nothing at the pin, or the Apple app isn't there.

A test counts when it is written: a disabled test still counts. CI says the tests run.
"""
import os
import re
import subprocess
import sys
from collections import Counter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SOURCES = "Sources/ChronicleKeeperKit"
TESTS = "Tests/ChronicleKeeperKitTests"
# The table of published adventures and the cases of its rules: {the Apple app's file: this one's}. They follow
# adventures.pin (scripts/update-adventures.sh), not PORTED_FROM.
ADVENTURES = {
    "Sources/PublishedAdventures/Resources/adventures.json": "adventures/src/main/resources/adventures.json",
    "Tests/PortVectors/adventure-levels.json": "record/src/test/resources/adventures/adventure-levels.json",
}
# The kit's client was this app's port of the Swift's, and its tests kept their names.
MODULES = ("adventures", "record", "record-files", "account", "screens", "level-notice", "demiplane", "device", "controls",
           "ledger-ui", "sheets-ui", "app", "kit/http")
ATTRIBUTES = r"(?:@\w+(?:\([^)]*\))?\s+)*"
# A test's attribute starts its line, after other attributes at most: "@Test" in a comment or a string is none.
SWIFT_TEST = re.compile(r"^\s*" + ATTRIBUTES + r"@Test(?![A-Za-z0-9_])")
KOTLIN_TEST = re.compile(r"^\s*" + ATTRIBUTES + r"@(?:Test|ParameterizedTest)(?![A-Za-z0-9_])")
SWIFT_SUITE = re.compile(r"^" + ATTRIBUTES + r"(?:(?:private|fileprivate|public|final)\s+)*"
                         r"(?:struct|class|actor|enum|extension)\s+([A-Za-z0-9_]+)")
SWIFT_FUNCTION = re.compile(r"\bfunc\s+`?([^`(]+?)`?\s*[(<]")
KOTLIN_FUNCTION = re.compile(r"\bfun\s+(?:`([^`]+)`|([A-Za-z0-9_]+))\s*\(")
KINDS = "left-out, later, or as:<KotlinName> for a source"


class CensusError(Exception):
    """Something the census can't work with; the message names the operation and what failed."""


def normalized(name):
    """`readsTheFirstRow` and `reads the first row` are the same test."""
    return re.sub(r"[^a-z0-9]", "", name.lower())


def swift_tests(text):
    """The (suite, test) pairs of a Swift test file, in order."""
    found, suite, waiting = [], "", False
    for line in text.splitlines():
        if line.lstrip().startswith("//"):
            continue
        suite_line = SWIFT_SUITE.match(line)
        if suite_line:
            suite = suite_line.group(1)
        test_at = SWIFT_TEST.match(line)
        waiting = waiting or bool(test_at)
        function = SWIFT_FUNCTION.search(line, test_at.end() if test_at else 0)
        if waiting and function:
            found.append((suite, function.group(1).strip()))
            waiting = False
    return found


def kotlin_tests(text):
    """The names of the tests in a Kotlin file."""
    found, waiting = [], False
    for line in text.splitlines():
        if line.lstrip().startswith("//"):
            continue
        test_at = KOTLIN_TEST.match(line)
        waiting = waiting or bool(test_at)
        function = KOTLIN_FUNCTION.search(line, test_at.end() if test_at else 0)
        if waiting and function:
            found.append(function.group(1) or function.group(2))
            waiting = False
    return found


class Apple:
    """The Apple app's repository, read at the pinned commit only, so its checkout may be on any branch."""

    def __init__(self):
        self.pin = self._pin()
        self.repository = os.environ.get("CHRONICLE_KEEPER", os.path.join(ROOT, "..", "chronicle-keeper"))
        if self._git("cat-file", "-e", self.pin + "^{commit}", check=False).returncode != 0:
            raise CensusError(f"Finding the pin: {self.repository} is no git repository with commit {self.pin} "
                              f"(set CHRONICLE_KEEPER, or fetch: git -C {self.repository} fetch origin)")

    def swift_files(self, folder, ending=".swift"):
        listed = self._git("ls-tree", "-r", "--name-only", self.pin, "--", folder).stdout.splitlines()
        return sorted(path for path in listed if path.endswith(ending))

    def text(self, path, commit=None):
        shown = self._git("show", f"{commit or self.pin}:{path}", check=False)
        if shown.returncode != 0:
            raise CensusError(f"Reading {path}: {shown.stderr.strip()}")
        return shown.stdout

    def _pin(self):
        try:
            with open(os.path.join(ROOT, "PORTED_FROM"), encoding="utf-8") as file:
                return file.read().strip()
        except OSError as error:
            raise CensusError(f"Reading the pin: {error}") from error

    def _git(self, *arguments, check=True):
        command = ["git", "-C", self.repository, *arguments]
        return subprocess.run(command, capture_output=True, text=True, check=check)


def base_name(path):
    return os.path.splitext(os.path.basename(path))[0]


def kotlin_files(kind):
    for module in MODULES:
        for folder, _, names in os.walk(os.path.join(ROOT, module, "src", kind)):
            yield from (os.path.join(folder, name) for name in names if name.endswith(".kt"))


def ported_tests():
    """The port's tests as {normalized name: Counter of the Kotlin files that have one}."""
    found = {}
    for path in kotlin_files("test"):
        with open(path, encoding="utf-8") as file:
            for name in kotlin_tests(file.read()):
                found.setdefault(normalized(name), Counter())[base_name(path).lower()] += 1
    return found


def kotlin_home(swift_name):
    """The Kotlin test file a Swift suite or test file is ported to by default: FooTests to FooTest."""
    return (swift_name[:-1] if swift_name.endswith("Tests") else swift_name).lower()


def take(kotlin, test, homes=None):
    """Spends one Kotlin test called `test`, from one of the files `homes` or from any file; False if none."""
    files = kotlin.get(normalized(test), Counter())
    for home in (homes if homes is not None else list(files)):
        if files[home] > 0:
            files[home] -= 1
            return True
    return False


def judge_tests(tests, noted, kotlin):
    """The state of every Swift test, and the noted ones the port has by now.

    `tests` is {file: [(suite, test)]}, `noted(file, suite, test)` gives "left-out", "later" or "". Each Kotlin
    test stands for one Swift test. Where two Swift tests share a name, a Kotlin test goes first to the Swift
    test whose suite or file it is named after, and only what is left is taken from anywhere.
    """
    keys = [(file, suite, test, index) for file in sorted(tests) for index, (suite, test) in enumerate(tests[file])]
    states = {key: noted(*key[:3]) or "missing" for key in keys}
    for at_home in (True, False):
        for key in keys:
            file, suite, test, _ = key
            homes = [kotlin_home(suite), kotlin_home(file)] if at_home else None
            if states[key] == "missing" and take(kotlin, test, homes):
                states[key] = "ported"
    stale = {key for key in keys if states[key] in ("left-out", "later") and take(kotlin, key[2])}
    return states, stale


def read_notes():
    """port-notes.tsv as {name: (kind, reason)}."""
    notes = {}
    path = os.path.join(ROOT, "port-notes.tsv")
    if not os.path.exists(path):
        return notes
    with open(path, encoding="utf-8") as file:
        for line in file.read().splitlines():
            if line and not line.startswith("#"):
                name, kind, reason = (line.split("\t") + ["", ""])[:3]
                if name in notes:
                    raise CensusError(f"Reading port-notes.tsv: {name} has two rows")
                notes[name] = (kind, reason)
    return notes


class Census:
    def __init__(self, apple, notes):
        self.notes = notes
        self.sources = {base_name(path): path for path in apple.swift_files(SOURCES)}
        self.tests = {base_name(path): swift_tests(apple.text(path))
                      for path in apple.swift_files(TESTS, "Tests.swift")}
        self.kotlin_sources = {base_name(path) for path in kotlin_files("main")}
        self.states, self.stale = judge_tests(self.tests, self._noted, ported_tests())
        self._check_notes()

    def source_status(self, name):
        kind, reason = self.notes.get(name, ("", ""))
        if kind == "left-out":
            return f"left out: {reason}"
        target = kind[3:] if kind.startswith("as:") else name
        if target not in self.kotlin_sources:
            return "MISSING"
        return "ported" if target == name else f"ported as {target}.kt"

    def test_states(self, file, suite=None):
        """Each test of a file, or of one of its suites: (place in the file, suite, test, state, stale)."""
        return [(index, found_suite, test, self.states[(file, found_suite, test, index)],
                 (file, found_suite, test, index) in self.stale)
                for index, (found_suite, test) in enumerate(self.tests[file])
                if suite is None or found_suite == suite]

    def _noted(self, file, suite, test):
        for name in (file, f"{file}/{suite}", f"{file}/{suite}/{test}"):
            kind = self.notes.get(name, ("", ""))[0]
            if kind in ("left-out", "later"):
                return kind
        return ""

    def _check_notes(self):
        suites = {f"{file}/{suite}" for file, found in self.tests.items() for suite, _ in found}
        tests = {f"{file}/{suite}/{test}" for file, found in self.tests.items() for suite, test in found}
        for name, (kind, _) in self.notes.items():
            is_test = name in self.tests or name in suites or name in tests
            if name not in self.sources and not is_test:
                raise CensusError(f"Reading port-notes.tsv: {name} names nothing at the pin")
            allowed = ("left-out", "later") if is_test else ("left-out",)
            if kind not in allowed and not (name in self.sources and re.fullmatch(r"as:[A-Za-z0-9_]+", kind)):
                raise CensusError(f"Reading port-notes.tsv: {name} has \"{kind}\", which is not {KINDS}")

    def has(self, name):
        file, _, suite = name.partition("/")
        if suite:
            return file in self.tests and any(found == suite for found, _ in self.tests[file])
        return name in self.sources or name in self.tests


def print_sources(census, wanted):
    """Prints the sources' rows and returns how many are ported, left out and missing."""
    counts = Counter()
    print(f"{'SOURCE':<34} {'FOLDER':<14} STATUS")
    for name, path in sorted(census.sources.items(), key=lambda item: item[1]):
        if wanted and name not in wanted:
            continue
        status = census.source_status(name)
        counts[status.split(":")[0].split(" as ")[0]] += 1
        print(f"{name:<34} {os.path.basename(os.path.dirname(path)):<14} {status}")
    return counts


def print_tests(census, wanted):
    """Prints a row per test file or wanted suite and returns the tests' states, counted."""
    counts, counted = Counter(), set()
    print(f"\n{'TESTS':<44} {'SWIFT':>5} {'PORTED':>6} {'OUT':>4} {'LATER':>5}  STATUS")
    for label, file, suite in test_rows(census, wanted):
        states = census.test_states(file, suite)
        row = Counter(state for _, _, _, state, _ in states)
        counts.update(state for index, _, _, state, _ in states if (file, index) not in counted)
        counted.update((file, state[0]) for state in states)
        owed = row["ported"] + row["missing"]
        status = "ok" if row["missing"] == 0 else ("MISSING" if row["ported"] == 0 else f"SHORT {row['ported']}/{owed}")
        print(f"{label:<44} {len(states):>5} {row['ported']:>6} {row['left-out']:>4} {row['later']:>5}  {status}")
        if wanted:
            for _, found_suite, test, state, stale in states:
                if state == "missing":
                    print(f"    missing: {found_suite}.{test}")
                elif stale:
                    print(f"    noted {state}, but a Kotlin test of this name exists: {found_suite}.{test}")
    return counts


def test_rows(census, wanted):
    if not wanted:
        return [(file, file, None) for file in sorted(census.tests)]
    rows = []
    for name in wanted:
        file, _, suite = name.partition("/")
        if file in census.tests:
            rows.append((name, file, suite or None))
    return rows


def adventures_line(apple):
    """Says which commit the table of adventures is from and whether the Apple app has a newer one."""
    try:
        with open(os.path.join(ROOT, "adventures.pin"), encoding="utf-8") as file:
            pairs = (line.strip().split("=", 1) for line in file if "=" in line)
            commit = dict(pairs)["commit"]
    except (OSError, KeyError) as error:
        raise CensusError(f"Reading adventures.pin: {error!r}") from error
    newer = False
    for theirs, ours in ADVENTURES.items():
        with open(os.path.join(ROOT, ours), encoding="utf-8") as file:
            shipped = file.read()
        if shipped != apple.text(theirs, commit):
            raise CensusError(f"Comparing the adventures: {ours} is not {theirs} at {commit} "
                              "(run scripts/update-adventures.sh)")
        newer = newer or shipped != apple.text(theirs, "origin/main")
    state = "the Apple app's main has a newer one" if newer else "the same as on the Apple app's main"
    return f"Adventures: the table of {commit[:8]}, {state}."


def run(arguments):
    apple = Apple()
    census = Census(apple, read_notes())
    for name in arguments:
        if not census.has(name):
            raise CensusError(f"Reading the arguments: {name} is no Swift source, test file or TestFile/Suite "
                              "at the pin")
    sources = print_sources(census, arguments)
    tests = print_tests(census, arguments)
    print(f"\nSources: {sources['ported']} ported, {sources['left out']} left out, {sources['MISSING']} MISSING. "
          f"Tests: {tests['ported']} ported, {tests['left-out']} left out, {tests['later']} later, "
          f"{tests['missing']} MISSING.")
    print(adventures_line(apple))
    return 1 if arguments and (sources["MISSING"] or tests["missing"]) else 0


def main():
    try:
        return run(sys.argv[1:])
    except CensusError as error:
        print(error, file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main())
