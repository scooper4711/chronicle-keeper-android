"""Every module of the app is measured: a list that leaves one out fails here instead of silently not counting it."""
import os
import re
import unittest
from functools import partial

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def text(*path):
    with open(os.path.join(ROOT, *path), encoding="utf-8") as file:
        return file.read()


def property_list(name):
    """The comma-separated values of a property of sonar-project.properties."""
    return re.search(r"^" + re.escape(name) + r"=(.*)$", text("sonar-project.properties"), re.M).group(1).split(",")


def included_modules():
    """The modules of settings.gradle.kts, without the kit's: tabletop-kit-android measures those."""
    names = re.findall(r'":([\w-]+)"', "".join(re.findall(r"^include\((.*)\)", text("settings.gradle.kts"), re.M)))
    return [name for name in names if not name.startswith("kit-")]


def holds_coverage(module):
    return "tabletopkit.kotlin-module" in text(module, "build.gradle.kts")


def is_checked(tasks, module):
    """Whether the tasks run the module's whole check, or its code limits when it has no coverage gate."""
    return f":{module}:check" in tasks or (not holds_coverage(module) and f":{module}:codeLimits" in tasks)


class ModuleListsTest(unittest.TestCase):
    def assert_all(self, modules, is_listed, where):
        self.assertEqual([], [module for module in modules if not is_listed(module)], f"missing in {where}")

    def test_reads_the_modules(self):
        self.assertIn("record", included_modules())
        self.assertTrue(holds_coverage("record"))

    def test_lines_are_counted_in_every_module(self):
        makefile = text("Makefile")
        self.assert_all(included_modules(), lambda m: f"--module {m}={m}/src/main" in makefile, "Makefile's code-lines")

    def test_sonar_reads_every_module(self):
        sources, tests = property_list("sonar.sources"), property_list("sonar.tests")
        self.assert_all(included_modules(), lambda m: f"{m}/src/main" in sources, "sonar.sources")
        folders = [f"{m}/src/{kind}" for m in included_modules() for kind in ("test", "testFixtures")]
        written = [folder for folder in folders if os.path.isdir(os.path.join(ROOT, folder))]
        self.assert_all(written, lambda folder: folder in tests, "sonar.tests")

    def test_coverage_and_limits_are_checked_in_every_module(self):
        for where in (("Makefile",), (".github", "workflows", "ci.yml")):
            tasks = re.findall(r":[\w-]+:\w+", text(*where))
            self.assert_all(included_modules(), partial(is_checked, tasks), where[-1])

    def test_sonar_gets_the_coverage_of_every_module_with_a_gate(self):
        workflow = text(".github", "workflows", "ci.yml")
        report = "{}/build/reports/jacoco/test/jacocoTestReport.xml"
        self.assert_all(filter(holds_coverage, included_modules()), lambda m: report.format(m) in workflow, "ci.yml")


if __name__ == "__main__":
    unittest.main()
