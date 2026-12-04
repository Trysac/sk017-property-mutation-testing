package io.github.trysac.property_mutation_testing

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Unit and end-to-end fixture tests covering SK017-R01..R10, CLI flags, formats, determinism, and exit codes.
 */
class PmtRulesAndCliTest {
    private val fixturesRoot: Path = Paths.get("src/test/resources/fixtures")

    @Test
    fun r01PositiveAndNegativeFixtures() {
        val pos =
            PmtCli.execute(
                listOf("props", fixturesRoot.resolve("props/r01_positive").toString(), "--format", "json"),
            )
        assertEquals(PmtCli.EXIT_FINDINGS, pos.exitCode)
        assertTrue(pos.findings.any { it.ruleId == RuleId.R01 })

        val neg =
            PmtCli.execute(
                listOf("props", fixturesRoot.resolve("props/r01_negative").toString(), "--format", "json"),
            )
        assertEquals(PmtCli.EXIT_OK, neg.exitCode)
        assertFalse(neg.findings.any { it.ruleId == RuleId.R01 })
    }

    @Test
    fun r02PositiveAndNegativeFixtures() {
        val pos =
            PmtCli.execute(
                listOf("props", fixturesRoot.resolve("props/r02_positive").toString(), "--format", "md"),
            )
        assertEquals(PmtCli.EXIT_FINDINGS, pos.exitCode)
        assertTrue(pos.findings.any { it.ruleId == RuleId.R02 })

        val neg =
            PmtCli.execute(
                listOf("props", fixturesRoot.resolve("props/r02_negative").toString(), "--format", "md"),
            )
        assertEquals(PmtCli.EXIT_OK, neg.exitCode)
        assertFalse(neg.findings.any { it.ruleId == RuleId.R02 })
    }

    @Test
    fun r03PositiveAndNegativeFixtures() {
        val pos =
            PmtCli.execute(
                listOf("props", fixturesRoot.resolve("props/r03_positive").toString(), "--format", "json"),
            )
        assertEquals(PmtCli.EXIT_FINDINGS, pos.exitCode)
        assertTrue(pos.findings.any { it.ruleId == RuleId.R03 })

        val neg =
            PmtCli.execute(
                listOf("props", fixturesRoot.resolve("props/r03_negative").toString(), "--format", "json"),
            )
        assertEquals(PmtCli.EXIT_OK, neg.exitCode)
        assertFalse(neg.findings.any { it.ruleId == RuleId.R03 })
    }

    @Test
    fun r04PositiveAndNegativeFixtures() {
        val pos =
            PmtCli.execute(
                listOf("props", fixturesRoot.resolve("props/r04_positive").toString(), "--format", "json"),
            )
        assertEquals(PmtCli.EXIT_FINDINGS, pos.exitCode)
        assertTrue(pos.findings.any { it.ruleId == RuleId.R04 })

        val neg =
            PmtCli.execute(
                listOf("props", fixturesRoot.resolve("props/r04_negative").toString(), "--format", "json"),
            )
        assertEquals(PmtCli.EXIT_OK, neg.exitCode)
        assertFalse(neg.findings.any { it.ruleId == RuleId.R04 })
    }

    @Test
    fun r05PositiveAndNegativeFixtures() {
        val pos =
            PmtCli.execute(
                listOf("props", fixturesRoot.resolve("props/r05_positive").toString(), "--format", "md"),
            )
        assertEquals(PmtCli.EXIT_FINDINGS, pos.exitCode)
        assertTrue(pos.findings.any { it.ruleId == RuleId.R05 })

        val neg =
            PmtCli.execute(
                listOf("props", fixturesRoot.resolve("props/r05_negative").toString(), "--format", "md"),
            )
        assertEquals(PmtCli.EXIT_OK, neg.exitCode)
        assertFalse(neg.findings.any { it.ruleId == RuleId.R05 })
    }

    @Test
    fun r06ToR10PositiveAndNegativePitReportFixtures() {
        val survivingReport = fixturesRoot.resolve("mutants/pit_surviving.xml").toString()
        val pos =
            PmtCli.execute(
                listOf("mutants", "--report", survivingReport, "--threshold", "70", "--format", "json"),
            )
        assertEquals(PmtCli.EXIT_FINDINGS, pos.exitCode)
        val rulesTriggered = pos.findings.map { it.ruleId }.toSet()
        assertTrue(RuleId.R06 in rulesTriggered)
        assertTrue(RuleId.R07 in rulesTriggered)
        assertTrue(RuleId.R08 in rulesTriggered)
        assertTrue(RuleId.R09 in rulesTriggered)
        assertTrue(RuleId.R10 in rulesTriggered)
        assertTrue(pos.output.contains("\"scorePercent\": 54"))

        val killedReport = fixturesRoot.resolve("mutants/pit_all_killed.xml").toString()
        val neg = PmtCli.execute(listOf("mutants", "--report", killedReport, "--threshold", "70", "--format", "md"))
        assertEquals(PmtCli.EXIT_OK, neg.exitCode)
        assertTrue(neg.findings.isEmpty())
    }

    @Test
    fun strykerAndGoMutestingReportsParseCorrectly() {
        val strykerReport = fixturesRoot.resolve("mutants/stryker_valid.json").toString()
        val strykerRes =
            PmtCli.execute(
                listOf("mutants", "--report", strykerReport, "--threshold", "70", "--format", "json"),
            )
        assertEquals(PmtCli.EXIT_OK, strykerRes.exitCode)
        assertTrue(strykerRes.output.contains("\"scorePercent\": 100"))

        val goReport = fixturesRoot.resolve("mutants/go_mutesting_valid.txt").toString()
        val goRes = PmtCli.execute(listOf("mutants", "--report", goReport, "--threshold", "70", "--format", "md"))
        assertEquals(PmtCli.EXIT_FINDINGS, goRes.exitCode)
        assertTrue(goRes.findings.any { it.ruleId == RuleId.R06 })
        assertTrue(goRes.findings.any { it.ruleId == RuleId.R09 })
    }

    @Test
    fun corruptReportAndInvalidUsageReturnExit2() {
        val corruptReport = fixturesRoot.resolve("mutants/corrupt_report.txt").toString()
        val corruptRes = PmtCli.execute(listOf("mutants", "--report", corruptReport))
        assertEquals(PmtCli.EXIT_USAGE, corruptRes.exitCode)

        assertEquals(PmtCli.EXIT_USAGE, PmtCli.execute(emptyList()).exitCode)
        assertEquals(PmtCli.EXIT_USAGE, PmtCli.execute(listOf("unknown")).exitCode)
        assertEquals(PmtCli.EXIT_USAGE, PmtCli.execute(listOf("props", "nonexistent_dir_xyz")).exitCode)
        assertEquals(PmtCli.EXIT_USAGE, PmtCli.execute(listOf("config", "--tool", "invalid_tool")).exitCode)
        assertEquals(PmtCli.EXIT_USAGE, PmtCli.execute(listOf("config", "--tool", "pit", "--format", "xml")).exitCode)
        assertEquals(
            PmtCli.EXIT_USAGE,
            PmtCli.execute(listOf("mutants", "--report", corruptReport, "--threshold", "200")).exitCode,
        )
    }

    @Test
    fun configCommandSupportsAllThreeToolsAndFormats() {
        for (tool in listOf("pit", "stryker", "go-mutesting")) {
            val mdRes = PmtCli.execute(listOf("pmt", "config", "--tool", tool, "--format", "md"))
            assertEquals(PmtCli.EXIT_OK, mdRes.exitCode)
            assertTrue(mdRes.output.contains(tool))

            val jsonRes = PmtCli.execute(listOf("config", "--tool", tool, "--threshold", "80", "--format", "json"))
            assertEquals(PmtCli.EXIT_OK, jsonRes.exitCode)
            assertTrue(jsonRes.output.contains("\"tool\": \"$tool\""))
        }
        val helpRes = PmtCli.execute(listOf("--help"))
        assertEquals(PmtCli.EXIT_OK, helpRes.exitCode)
    }

    @Test
    fun outputIsByteIdenticalAcrossRuns(
        @TempDir tempDir: Path,
    ) {
        val goFile = tempDir.resolve("codec.go")
        Files.writeString(
            goFile,
            """
            package codec
            func encodePacket(s string) string { return s }
            func decodePacket(s string) string { return s }
            func normalizeTag(s string) string { return s }
            """.trimIndent(),
        )
        val args = listOf("props", tempDir.toString(), "--lang", "go", "--format", "json")
        val run1 = PmtCli.execute(args)
        val run2 = PmtCli.execute(args)
        assertEquals(run1.exitCode, run2.exitCode)
        assertEquals(run1.output, run2.output)

        val mutArgs =
            listOf(
                "mutants",
                "--report",
                fixturesRoot.resolve("mutants/pit_surviving.xml").toString(),
                "--format",
                "json",
            )
        val mutRun1 = PmtCli.execute(mutArgs)
        val mutRun2 = PmtCli.execute(mutArgs)
        assertEquals(mutRun1.output, mutRun2.output)
    }

    @Test
    fun strykerSurvivingAndUncoveredBranchesAreCategorized() {
        val rawJson =
            """
            {
              "files": {
                "OrderProcessor.cs": {
                  "mutants": [
                    {"id": "1", "mutatorName": "Equality boundary", "line": 12, "status": "Survived", "description": "boundary check"},
                    {"id": "2", "mutatorName": "ReturnValue", "line": 20, "status": "Survived", "description": "return value mutated"},
                    {"id": "3", "mutatorName": "Statement", "line": 30, "status": "NoCoverage", "description": "logger equivalent diagnostic"}
                  ]
                }
              }
            }
            """.trimIndent()
        val analysis = MutantsAnalyzer.analyzeContent(rawJson, "stryker.json", 50)
        val ruleSet = analysis.findings.map { it.ruleId }.toSet()
        assertTrue(RuleId.R06 in ruleSet)
        assertTrue(RuleId.R07 in ruleSet)
        assertTrue(RuleId.R08 in ruleSet)
        assertTrue(RuleId.R09 in ruleSet)
    }
}
