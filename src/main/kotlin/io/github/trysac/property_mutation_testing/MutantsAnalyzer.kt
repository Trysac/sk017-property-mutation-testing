package io.github.trysac.property_mutation_testing

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * Parses PIT XML, Stryker.NET JSON, and go-mutesting text reports,
 * computes mutation scores, and emits `SK017-R06`..`SK017-R10` findings.
 */
public object MutantsAnalyzer {
    /** Maximum allowed report size in bytes (2 MiB). */
    public const val MAX_REPORT_BYTES: Long = 2_097_152L

    private const val MIN_THRESHOLD: Int = 0
    private const val MAX_THRESHOLD: Int = 100
    private const val PERCENT_SCALE: Int = 100
    private val BOUNDARY_MARKERS = listOf("boundary", "equality operator", "branch/condition")

    /**
     * Reads and analyzes a mutation report at [reportPath] against [threshold].
     *
     * @throws UsageException if the file does not exist, exceeds size limits, or is malformed.
     */
    public fun analyzeReport(
        reportPath: Path,
        threshold: Int = ConfigGenerator.DEFAULT_THRESHOLD,
    ): MutationAnalysisResult {
        requireThreshold(threshold)
        if (!Files.exists(reportPath) || !Files.isRegularFile(reportPath)) {
            usageError("REPORT_NOT_FOUND", "Mutation report not found: $reportPath")
        }
        if (Files.size(reportPath) > MAX_REPORT_BYTES) {
            usageError("REPORT_TOO_LARGE", "Mutation report exceeds $MAX_REPORT_BYTES bytes: ${reportPath.name}")
        }
        val content = reportPath.readText().replace("\r\n", "\n")
        return analyzeContent(content, reportPath.name, threshold)
    }

    /**
     * Analyzes raw mutation report [content] and returns a [MutationAnalysisResult].
     *
     * @throws UsageException if [content] cannot be parsed as PIT XML, Stryker JSON, or go-mutesting output.
     */
    public fun analyzeContent(
        content: String,
        reportName: String = "report",
        threshold: Int = ConfigGenerator.DEFAULT_THRESHOLD,
    ): MutationAnalysisResult {
        requireThreshold(threshold)
        val trimmed = content.trim()
        if (trimmed.isEmpty()) {
            usageError("EMPTY_REPORT", "Mutation report is empty: $reportName")
        }
        val (tool, records) =
            when {
                trimmed.startsWith("<") -> MutationTool.PIT to PitXmlParser.parse(trimmed)
                trimmed.startsWith("{") -> MutationTool.STRYKER to StrykerJsonParser.parse(trimmed)
                else -> MutationTool.GO_MUTESTING to GoMutestingParser.parse(trimmed)
            }
        return buildAnalysis(tool, records, reportName, threshold)
    }

    private fun requireThreshold(threshold: Int) {
        if (threshold !in MIN_THRESHOLD..MAX_THRESHOLD) {
            usageError("INVALID_THRESHOLD", "Threshold must be between 0 and 100, got: $threshold")
        }
    }

    private fun buildAnalysis(
        tool: MutationTool,
        records: List<MutantRecord>,
        reportName: String,
        threshold: Int,
    ): MutationAnalysisResult {
        val total = records.size
        val killed = records.count { it.status == MutantStatus.KILLED }
        val score = if (total == 0) PERCENT_SCALE else (killed * PERCENT_SCALE) / total
        val findings = records.flatMap { findingsFor(it) }.toMutableList()
        if (score < threshold) {
            findings +=
                Finding(
                    ruleId = RuleId.R09,
                    severity = RuleId.R09.defaultSeverity,
                    file = reportName,
                    line = 1,
                    symbol = "mutationScore",
                    message = "Mutation score $score% ($killed/$total) is below threshold $threshold%.",
                )
        }
        return MutationAnalysisResult(
            tool = tool,
            totalMutants = total,
            killedMutants = killed,
            survivedMutants = records.count { it.status == MutantStatus.SURVIVED },
            noCoverageMutants = records.count { it.status == MutantStatus.NO_COVERAGE },
            scorePercent = score,
            threshold = threshold,
            findings = findings.sorted(),
        )
    }

    private fun findingsFor(record: MutantRecord): List<Finding> {
        val name = shortMutator(record.mutator)
        return when (record.status) {
            MutantStatus.KILLED -> {
                emptyList()
            }

            MutantStatus.NO_COVERAGE -> {
                listOf(
                    recordFinding(RuleId.R08, record, "Mutant '$name' in '${record.method}' has no test coverage."),
                )
            }

            MutantStatus.SURVIVED -> {
                survivedFindings(record, name)
            }
        }
    }

    private fun survivedFindings(
        record: MutantRecord,
        name: String,
    ): List<Finding> {
        val findings = mutableListOf<Finding>()
        if (record.equivalentCandidate) {
            findings +=
                recordFinding(
                    RuleId.R10,
                    record,
                    "Candidate equivalent mutant '$name' in '${record.method}' " +
                        "(${record.description}): review and document, never discard silently.",
                )
        }
        val lower = record.mutator.lowercase()
        if (BOUNDARY_MARKERS.any { lower.contains(it) }) {
            findings +=
                recordFinding(
                    RuleId.R06,
                    record,
                    "Surviving conditional boundary mutant '$name' in '${record.method}'.",
                )
        } else if (lower.contains("return") || lower.contains("emptymethods")) {
            findings +=
                recordFinding(RuleId.R07, record, "Surviving return value mutant '$name' in '${record.method}'.")
        }
        return findings
    }

    private fun recordFinding(
        rule: RuleId,
        record: MutantRecord,
        message: String,
    ): Finding =
        Finding(
            ruleId = rule,
            severity = rule.defaultSeverity,
            file = record.file,
            line = record.line,
            symbol = record.method,
            message = message,
        )

    private fun shortMutator(mutator: String): String = mutator.substringAfterLast('.')
}
