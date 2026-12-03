package io.github.trysac.property_mutation_testing

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.constraints.IntRange
import net.jqwik.api.constraints.NotBlank
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property-based tests verifying determinism, ordering invariants, and threshold arithmetic.
 */
class PmtPropertiesTest {
    @Property
    fun findingsSortingIsDeterministicAndIdempotent(
        @ForAll @NotBlank fileA: String,
        @ForAll @NotBlank fileB: String,
        @ForAll @IntRange(min = 1, max = 500) lineA: Int,
        @ForAll @IntRange(min = 1, max = 500) lineB: Int,
    ) {
        val f1 = Finding(RuleId.R06, Severity.WARNING, fileA, lineA, "symA", "msgA")
        val f2 = Finding(RuleId.R01, Severity.WARNING, fileB, lineB, "symB", "msgB")
        val forward = listOf(f1, f2).sorted()
        val reverse = listOf(f2, f1).sorted()
        assertEquals(forward, reverse)
        assertEquals(forward, forward.sorted())
    }

    @Property
    fun thresholdCheckTriggersR09IfAndOnlyIfScoreBelowThreshold(
        @ForAll @IntRange(min = 0, max = 10) killed: Int,
        @ForAll @IntRange(min = 1, max = 10) survived: Int,
        @ForAll @IntRange(min = 0, max = 100) threshold: Int,
    ) {
        val lines =
            buildString {
                repeat(killed) {
                    append("PASS \"arithmetic/base\" with checksum a1b2 in pkg/a.go:${it + 1} (fn)\n")
                }
                repeat(survived) {
                    append("FAIL \"branch/condition\" with checksum c3d4 in pkg/a.go:${it + 20} (fn)\n")
                }
            }
        val res = MutantsAnalyzer.analyzeContent(lines, "go.txt", threshold)
        val expectedScore = (killed * 100) / (killed + survived)
        assertEquals(expectedScore, res.scorePercent)
        val hasR09 = res.findings.any { it.ruleId == RuleId.R09 }
        assertTrue(hasR09 == (expectedScore < threshold))
    }

    @Property
    fun exceptionSanitizationCapsLongMessages(
        @ForAll @NotBlank chunk: String,
    ) {
        val repeated = chunk.repeat(200)
        val ex = UsageException("TEST_CODE", repeated)
        assertTrue((ex.message ?: "").length <= 183)
    }
}
