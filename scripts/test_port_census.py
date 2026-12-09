"""Tests of the port census's reading of Swift and Kotlin tests: python3 -m unittest discover -s scripts"""
import unittest

from collections import Counter

from port_census import judge_tests, kotlin_tests, normalized, swift_tests

SWIFT = '''
import Testing

@Suite("Money")
struct MoneyTests {
    @Test func formatsGold() {
        #expect(true)
    }

    // @Test func commentedOut() {}

    @Test(arguments: [
        "1", "2",
    ])
    func parsesGold(text: String) {}

    @Test("With a title") func `reads the first row`() async throws {}

    func helper() {}
}

private struct RewardTablesTests {
    @Test
    func startingFunds() {}
}

@Testable struct NotATest { func ignored() {} }

@MainActor @Suite("Two words") struct LedgerTests {
    /// Like the @Test above.
    func notATestEither() {}

    @MainActor @Test func balances() {}
}
'''

KOTLIN = '''
class MoneyTest {
    @Test
    fun `formats gold`() {}

    @Test fun parsesGold() {}

    // @Test fun commentedOut() {}

    @ParameterizedTest
    @ValueSource(strings = ["a"])
    fun `reads the first row`(text: String) {}

    private fun helper() {}

    /** Like Swift's @Test of the same name. */
    private fun helperAfterAComment() {}

    @Suppress("unused") @Test fun balances() {}

    @TestFactory fun notCounted() {}
}
'''


class PortCensusTest(unittest.TestCase):
    def test_swift_tests_are_found_with_their_suite(self):
        self.assertEqual(
            [("MoneyTests", "formatsGold"), ("MoneyTests", "parsesGold"), ("MoneyTests", "reads the first row"),
             ("RewardTablesTests", "startingFunds"), ("LedgerTests", "balances")],
            swift_tests(SWIFT))

    def test_kotlin_tests_are_found_whether_named_as_a_function_or_a_sentence(self):
        self.assertEqual(["formats gold", "parsesGold", "reads the first row", "balances"], kotlin_tests(KOTLIN))

    def test_a_function_name_and_its_sentence_are_the_same_test(self):
        self.assertEqual(normalized("readsThe2ndRow"), normalized("reads the 2nd row"))
        self.assertNotEqual(normalized("readsTheRow"), normalized("readsTheRows"))

    def test_every_swift_test_of_the_sample_has_its_kotlin_test(self):
        swift = sorted(normalized(test) for _, test in swift_tests(SWIFT) if test != "startingFunds")
        self.assertEqual(swift, sorted(normalized(test) for test in kotlin_tests(KOTLIN)))


    def test_a_shared_name_goes_to_the_suite_the_kotlin_file_is_named_after(self):
        tests = {"BoonTests": [("BoonLibraryTests", "savesAndFindsAFile"), ("BoonLibraryTests", "listsBoons")],
                 "ChronicleLibraryTests": [("ChronicleLibraryTests", "savesAndFindsAFile")]}
        kotlin = {"savesandfindsafile": Counter({"chroniclelibrarytest": 1})}
        states, _ = judge_tests(tests, lambda *_: "", kotlin)
        self.assertEqual("ported", states[("ChronicleLibraryTests", "ChronicleLibraryTests", "savesAndFindsAFile", 0)])
        self.assertEqual("missing", states[("BoonTests", "BoonLibraryTests", "savesAndFindsAFile", 0)])

    def test_a_test_in_a_file_of_another_name_is_found_all_the_same(self):
        tests = {"MoneyTests": [("RewardTablesTests", "startingFunds")]}
        states, _ = judge_tests(tests, lambda *_: "", {"startingfunds": Counter({"campaignrulestest": 1})})
        self.assertEqual(["ported"], list(states.values()))

    def test_one_kotlin_test_stands_for_one_swift_test_only(self):
        tests = {"ATests": [("ATests", "eitherAndEach")], "BTests": [("BTests", "eitherAndEach")]}
        states, _ = judge_tests(tests, lambda *_: "", {"eitherandeach": Counter({"elsewheretest": 1})})
        self.assertEqual(["missing", "ported"], sorted(states.values()))

    def test_a_noted_test_is_not_looked_for_but_is_reported_once_the_port_has_it(self):
        tests = {"ATests": [("ATests", "waits"), ("ATests", "stillWaits")]}
        states, stale = judge_tests(tests, lambda *_: "later", {"waits": Counter({"atest": 1})})
        self.assertEqual({"later"}, set(states.values()))
        self.assertEqual({("ATests", "ATests", "waits", 0)}, stale)


if __name__ == "__main__":
    unittest.main()
