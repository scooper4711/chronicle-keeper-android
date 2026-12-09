"""Tests of the port census's reading of Swift and Kotlin tests: python3 -m unittest discover -s scripts"""
import unittest

from port_census import kotlin_tests, normalized, swift_tests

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

    @TestFactory fun notCounted() {}
}
'''


class PortCensusTest(unittest.TestCase):
    def test_swift_tests_are_found_with_their_suite(self):
        self.assertEqual(
            [("MoneyTests", "formatsGold"), ("MoneyTests", "parsesGold"), ("MoneyTests", "reads the first row"),
             ("RewardTablesTests", "startingFunds")],
            swift_tests(SWIFT))

    def test_kotlin_tests_are_found_whether_named_as_a_function_or_a_sentence(self):
        self.assertEqual(["formats gold", "parsesGold", "reads the first row"], kotlin_tests(KOTLIN))

    def test_a_function_name_and_its_sentence_are_the_same_test(self):
        self.assertEqual(normalized("readsThe2ndRow"), normalized("reads the 2nd row"))
        self.assertNotEqual(normalized("readsTheRow"), normalized("readsTheRows"))

    def test_every_swift_test_of_the_sample_has_its_kotlin_test(self):
        swift = sorted(normalized(test) for _, test in swift_tests(SWIFT) if test != "startingFunds")
        self.assertEqual(swift, sorted(normalized(test) for test in kotlin_tests(KOTLIN)))


if __name__ == "__main__":
    unittest.main()
