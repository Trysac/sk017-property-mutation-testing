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

    private val pitMutationBlockRegex = Regex("""<mutation\b([^>]*)>(.*?)</mutation>""", setOf(RegexOption.DOT_MATCHES_ALL))
    private val xmlAttrRegex = Regex("""(\w+)\s*=\s*"([^"]*)"""")

    private val strykerFileBlockRegex = Regex(
        """"([^"]+\.(?:cs|fs|vb))"\s*:\s*\{.*?"mutants"\s*:\s*\[(.*?)\]\s*\}""",
        setOf(RegexOption.DOT_MATCHES_ALL),
    )
    private val strykerMutantObjectRegex = Regex(
        """\{[^{}]*"mutatorName"\s*:\s*"([^"]+)"[^{}]*\}""",
        setOf(RegexOption.DOT_MATCHES_ALL),
    )
    private val strykerStatusRegex = Regex(""""status"\s*:\s*"([^"]+)"""")
    private val strykerLineRegex = Regex(""""line"\s*:\s*(\d+)""")
    private val strykerReplacementRegex = Regex(""""replacement"\s*:\s*"([^"]*)"""")
    private val strykerDescriptionRegex = Regex(""""description"\s*:\s*"([^"]*)"""")

    private val goMutestingLineRegex = Regex(
        """^(PASS|FAIL|SKIP)\s+"([^"]+)"\s+with\s+checksum\s+[A-Fa-f0-9]+\s+in\s+([^:\s]+):(\d+)\s*(?:\(([^)]+)\))?""",
    )

    /**
     * Reads and analyzes a mutation report at [reportPath] against [threshold].
     *
     * @throws UsageException if the file does not exist, exceeds size limits, or is malformed.
     */
    public fun analyzeReport(
        reportPath: Path,
        threshold: Int = ConfigGenerator.DEFAULT_THRESHOLD,
    ): MutationAnalysisResult {
        if (threshold !in MIN_THRESHOLD..MAX_THRESHOLD) {
            throw UsageException("INVALID_THRESHOLD", "Threshold must be between 0 and 100, got: $threshold")
        }
        if (!Files.exists(reportPath) || !Files.isRegularFile(reportPath)) {
            throw UsageException("REPORT_NOT_FOUND", "Mutation report not found: $reportPath")
        }
        val size = Files.size(reportPath)
        if (size > MAX_REPORT_BYTES) {
            throw UsageException("REPORT_TOO_LARGE", "Mutation report exceeds $MAX_REPORT_BYTES bytes: ${reportPath.name}")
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
        if (threshold !in MIN_THRESHOLD..MAX_THRESHOLD) {
            throw UsageException("INVALID_THRESHOLD", "Threshold must be between 0 and 100, got: $threshold")
        }
        val trimmed = content.trim()
        if (trimmed.isEmpty()) {
            throw UsageException("EMPTY_REPORT", "Mutation report is empty: $reportName")
        }
        val (tool, records) = when {
            trimmed.startsWith("<") -> MutationTool.PIT to parsePitXml(trimmed)
            trimmed.startsWith("{") -> MutationTool.STRYKER to parseStrykerJson(trimmed)
            else -> MutationTool.GO_MUTESTING to parseGoMutesting(trimmed)
        }
        return buildAnalysis(tool, records, reportName, threshold)
    }

    private fun parsePitXml(xml: String): List<MutantRecord> {
        if (!xml.contains("<mutations") || !xml.contains("</mutations>")) {
            throw UsageException("CORRUPT_PIT_XML", "Invalid or truncated PIT XML report")
        }
        val matches = pitMutationBlockRegex.findAll(xml).toList()
        if (matches.isEmpty()) {
            throw UsageException("CORRUPT_PIT_XML", "PIT XML report contains no valid <mutation> entries")
        }
        return matches.map { match ->
            val attrs = xmlAttrRegex.findAll(match.groupValues[1]).associate {
                it.groupValues[1] to it.groupValues[2]
            }
            val body = match.groupValues[2]
            val statusRaw = attrs["status"] ?: throw UsageException("CORRUPT_PIT_XML", "Missing status attribute in PIT mutation")
            val sourceFile = extractXmlTag(body, "sourceFile")
            val mutatedMethod = extractXmlTag(body, "mutatedMethod").ifEmpty { "unknown" }
            val lineNumber = extractXmlTag(body, "lineNumber").toIntOrNull()
                ?: throw UsageException("CORRUPT_PIT_XML", "Invalid or missing lineNumber in PIT XML")
            val mutator = extractXmlTag(body, "mutator")
            if (sourceFile.isEmpty() || mutator.isEmpty()) {
                throw UsageException("CORRUPT_PIT_XML", "Missing sourceFile or mutator in PIT XML")
            }
            val description = extractXmlTag(body, "description")
            val status = when (statusRaw.uppercase()) {
                "KILLED", "TIMED_OUT", "MEMORY_ERROR" -> MutantStatus.KILLED
                "NO_COVERAGE" -> MutantStatus.NO_COVERAGE
                "SURVIVED", "NON_VIABLE", "RUN_ERROR" -> MutantStatus.SURVIVED
                else -> throw UsageException("CORRUPT_PIT_XML", "Unknown PIT status: $statusRaw")
            }
            MutantRecord(
                file = sourceFile,
                line = lineNumber,
                mutator = mutator,
                method = mutatedMethod,
                status = status,
                description = description,
                equivalentCandidate = isEquivalentCandidate(mutator, mutatedMethod, description),
            )
        }
    }

    private fun extractXmlTag(
        body: String,
        tag: String,
    ): String {
        val regex = Regex("""<$tag>(.*?)</$tag>""", RegexOption.DOT_MATCHES_ALL)
        return regex.find(body)?.groupValues?.get(1)?.trim() ?: ""
    }

    private fun parseStrykerJson(json: String): List<MutantRecord> {
        if (!json.contains("\"files\"") || !json.endsWith("}")) {
            throw UsageException("CORRUPT_STRYKER_JSON", "Invalid or truncated Stryker.NET JSON report")
        }
        val fileMatches = strykerFileBlockRegex.findAll(json).toList()
        if (fileMatches.isEmpty()) {
            throw UsageException("CORRUPT_STRYKER_JSON", "Stryker.NET JSON report contains no valid file mutant blocks")
        }
        val records = mutableListOf<MutantRecord>()
        for (fileMatch in fileMatches) {
            val filePath = fileMatch.groupValues[1]
            val mutantsBlock = fileMatch.groupValues[2]
            val mutantObjects = strykerMutantObjectRegex.findAll(mutantsBlock).toList()
            if (mutantObjects.isEmpty()) {
                throw UsageException("CORRUPT_STRYKER_JSON", "No mutants parsed for file $filePath")
            }
            for (obj in mutantObjects) {
                val rawObj = obj.value
                val mutatorName = obj.groupValues[1]
                val statusStr = strykerStatusRegex.find(rawObj)?.groupValues?.get(1)
                    ?: throw UsageException("CORRUPT_STRYKER_JSON", "Missing status in Stryker mutant")
                val line = strykerLineRegex.find(rawObj)?.groupValues?.get(1)?.toIntOrNull()
                    ?: throw UsageException("CORRUPT_STRYKER_JSON", "Missing line number in Stryker mutant")
                val description = strykerDescriptionRegex.find(rawObj)?.groupValues?.get(1)
                    ?: strykerReplacementRegex.find(rawObj)?.groupValues?.get(1)
                    ?: mutatorName
                val status = when (statusStr.lowercase()) {
                    "killed", "timeout" -> MutantStatus.KILLED
                    "nocoverage" -> MutantStatus.NO_COVERAGE
                    "survived" -> MutantStatus.SURVIVED
                    else -> throw UsageException("CORRUPT_STRYKER_JSON", "Unknown Stryker mutant status: $statusStr")
                }
                records += MutantRecord(
                    file = filePath,
                    line = line,
                    mutator = mutatorName,
                    method = mutatorName,
                    status = status,
                    description = description,
                    equivalentCandidate = isEquivalentCandidate(mutatorName, mutatorName, description),
                )
            }
        }
        return records
    }

    private fun parseGoMutesting(text: String): List<MutantRecord> {
        val records = mutableListOf<MutantRecord>()
        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) {
                continue
            }
            val match = goMutestingLineRegex.find(line) ?: continue
            val outcome = match.groupValues[1]
            val mutator = match.groupValues[2]
            val file = match.groupValues[3]
            val lineNo = match.groupValues[4].toIntOrNull()
                ?: throw UsageException("CORRUPT_GO_MUTESTING", "Invalid line number in go-mutesting output")
            val detail = match.groupValues[5].ifEmpty { mutator }
            val status = when (outcome) {
                "PASS" -> MutantStatus.KILLED
                "FAIL" -> MutantStatus.SURVIVED
                "SKIP" -> MutantStatus.NO_COVERAGE
                else -> MutantStatus.SURVIVED
            }
            records += MutantRecord(
                file = file,
                line = lineNo,
                mutator = mutator,
                method = detail,
                status = status,
                description = detail,
                equivalentCandidate = isEquivalentCandidate(mutator, detail, detail),
            )
        }
        if (records.isEmpty()) {
            throw UsageException("CORRUPT_REPORT", "Unrecognized or corrupt mutation report format")
        }
        return records
    }

    private fun buildAnalysis(
        tool: MutationTool,
        records: List<MutantRecord>,
        reportName: String,
        threshold: Int,
    ): MutationAnalysisResult {
        val total = records.size
        val killed = records.count { it.status == MutantStatus.KILLED }
        val survived = records.count { it.status == MutantStatus.SURVIVED }
        val noCoverage = records.count { it.status == MutantStatus.NO_COVERAGE }
        val score = if (total == 0) PERCENT_SCALE else (killed * PERCENT_SCALE) / total
        val findings = mutableListOf<Finding>()
        for (record in records) {
            when (record.status) {
                MutantStatus.KILLED -> Unit
                MutantStatus.NO_COVERAGE -> {
                    findings += Finding(
                        ruleId = RuleId.R08,
                        severity = RuleId.R08.defaultSeverity,
                        file = record.file,
                        line = record.line,
                        symbol = record.method,
                        message = "Mutant '${shortMutator(record.mutator)}' in '${record.method}' has no test coverage.",
                    )
                }
                MutantStatus.SURVIVED -> {
                    if (record.equivalentCandidate) {
                        findings += Finding(
                            ruleId = RuleId.R10,
                            severity = RuleId.R10.defaultSeverity,
                            file = record.file,
                            line = record.line,
                            symbol = record.method,
                            message = "Candidate equivalent mutant '${shortMutator(record.mutator)}' in '${record.method}' (${record.description}): review and document, never discard silently.",
                        )
                    }
                    if (isBoundaryMutator(record.mutator)) {
                        findings += Finding(
                            ruleId = RuleId.R06,
                            severity = RuleId.R06.defaultSeverity,
                            file = record.file,
                            line = record.line,
                            symbol = record.method,
                            message = "Surviving conditional boundary mutant '${shortMutator(record.mutator)}' in '${record.method}'.",
                        )
                    } else if (isReturnValueMutator(record.mutator)) {
                        findings += Finding(
                            ruleId = RuleId.R07,
                            severity = RuleId.R07.defaultSeverity,
                            file = record.file,
                            line = record.line,
                            symbol = record.method,
                            message = "Surviving return value mutant '${shortMutator(record.mutator)}' in '${record.method}'.",
                        )
                    }
                }
            }
        }
        if (score < threshold) {
            findings += Finding(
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
            survivedMutants = survived,
            noCoverageMutants = noCoverage,
            scorePercent = score,
            threshold = threshold,
            findings = findings.sorted(),
        )
    }

    private fun isBoundaryMutator(mutator: String): Boolean {
        val lower = mutator.lowercase()
        return lower.contains("conditionalsboundary") ||
            lower.contains("boundary") ||
            lower.contains("equality operator") ||
            lower.contains("branch/condition")
    }

    private fun isReturnValueMutator(mutator: String): Boolean {
        val lower = mutator.lowercase()
        return lower.contains("returnvals") ||
            lower.contains("returnvalue") ||
            lower.contains("emptymethods") ||
            lower.contains("booleanreturn") ||
            lower.contains("nullreturn") ||
            lower.contains("primitivereturn") ||
            lower.contains("return")
    }

    private fun isEquivalentCandidate(
        mutator: String,
        method: String,
        description: String,
    ): Boolean {
        val combined = "$mutator $method $description".lowercase()
        return combined.contains("equivalent") ||
            combined.contains("hashcode") ||
            combined.contains("tostring") ||
            combined.contains("logging") ||
            combined.contains("logger") ||
            combined.contains("capacity")
    }

    private fun shortMutator(mutator: String): String =
        mutator.substringAfterLast('.')
}
