package io.github.trysac.property_mutation_testing

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * Analyzes source and test files for missing property-based tests (`SK017-R01`..`R03`)
 * and defective property test definitions (`SK017-R04`..`R05`).
 */
public object PropsAnalyzer {
    /** Maximum allowed file size in bytes (1 MiB) for untrusted source files. */
    public const val MAX_FILE_BYTES: Long = 1_048_576L

    /** Maximum directory traversal depth. */
    public const val MAX_DIRECTORY_DEPTH: Int = 16

    /** Maximum number of source files analyzed in one invocation. */
    public const val MAX_FILES_ANALYZED: Int = 500

    private val funDeclRegex =
        Regex(
            """(?:fun|func|public\s+[\w<>\[\],?]+|internal\s+[\w<>\[\],?]+|static\s+[\w<>\[\],?]+)""" +
                """\s+([A-Za-z0-9_]+)\s*\(""",
        )

    private val encodeNameRegex =
        Regex("""^(?:encode|serialize|marshal|toJson|toBytes)([A-Z0-9_]\w*)?$""", RegexOption.IGNORE_CASE)
    private val decodeNameRegex =
        Regex("""^(?:decode|deserialize|unmarshal|fromJson|fromBytes)([A-Z0-9_]\w*)?$""", RegexOption.IGNORE_CASE)
    private val decodeCallRegex =
        Regex("""(decode|deserialize|unmarshal|fromJson|fromBytes)\w*""", RegexOption.IGNORE_CASE)
    private val normalizeNameRegex = Regex("""^(?:normalize|canonicalize|sanitize|clean| slugify\w*)[A-Za-z0-9_]*$""")
    private val sortNameRegex =
        Regex("""^(?:sort|orderBy|quicksort|mergesort)[A-Za-z0-9_]*$""", RegexOption.IGNORE_CASE)

    private val constantGeneratorRegex =
        Regex(
            """(Arbitraries\.just\s*\(|Gen\.Constant\s*\(|rapid\.Just\s*\(|Arb\.constant\s*\(|""" +
                """alwaysReturnsConstant\s*\(|return\s+1\b\s*;?\s*//\s*constant-generator|""" +
                """Generator\.constant\s*\()""",
        )

    private val trivialAssertionRegex =
        Regex(
            """(assertTrue\s*\(\s*true\s*\)|assertEquals\s*\(\s*([A-Za-z0-9_]+)\s*,\s*\2\s*\)|""" +
                """Assert\.True\s*\(\s*true\s*\)|return\s+true\s*//\s*trivial)""",
        )

    /**
     * Scans [target] (a file or directory) and returns a deterministically sorted list of findings.
     *
     * @param target File or directory path to inspect.
     * @param explicitLang Optional language filter.
     * @throws UsageException if [target] does not exist, exceeds limits, or contains no matching files.
     */
    public fun analyze(
        target: Path,
        explicitLang: SourceLanguage? = null,
    ): List<Finding> {
        if (!Files.exists(target)) {
            usageError("PATH_NOT_FOUND", "Input path does not exist: $target")
        }
        val files = SourceCollector.collect(target, explicitLang)
        if (files.isEmpty()) {
            usageError("NO_SOURCE_FILES", "No supported source files found under: $target")
        }
        val parsedFiles =
            files.map { file ->
                if (Files.size(file) > MAX_FILE_BYTES) {
                    usageError("FILE_TOO_LARGE", "Source file exceeds $MAX_FILE_BYTES bytes: ${file.name}")
                }
                val lang = explicitLang ?: SourceLanguage.fromFileName(file.name) ?: SourceLanguage.KOTLIN
                ParsedSourceFile(
                    SourceCollector.relativeDisplayPath(target, file),
                    lang,
                    file.readText().replace("\r\n", "\n"),
                )
            }
        return analyzeSources(parsedFiles)
    }

    /**
     * Analyzes in-memory [sources] and returns sorted findings.
     */
    internal fun analyzeSources(sources: List<ParsedSourceFile>): List<Finding> {
        val allTestText = sources.filter { it.isTestFile() }.joinToString("\n") { it.content }
        val allCombinedText = sources.joinToString("\n") { it.content }
        val corpusForPropertySearch = allTestText.ifEmpty { allCombinedText }
        val findings = mutableListOf<Finding>()
        for (source in sources) {
            findings += inspectFunctions(source, corpusForPropertySearch)
            findings += inspectPropertySmells(source)
        }
        return findings.sorted()
    }

    private fun inspectFunctions(
        source: ParsedSourceFile,
        testCorpus: String,
    ): List<Finding> {
        if (source.isTestFile()) {
            return emptyList()
        }
        val declaredFunctions =
            source.content.lines().flatMapIndexed { idx, line ->
                funDeclRegex.findAll(line).map { DeclaredFunction(it.groupValues[1], idx + 1) }.toList()
            }
        val hasDecode =
            declaredFunctions.any { decodeNameRegex.matches(it.name) } || testCorpus.contains(decodeCallRegex)
        return declaredFunctions.flatMap { functionFindings(source, it, hasDecode, testCorpus) }
    }

    private fun functionFindings(
        source: ParsedSourceFile,
        fn: DeclaredFunction,
        hasDecode: Boolean,
        testCorpus: String,
    ): List<Finding> {
        val findings = mutableListOf<Finding>()
        if (encodeNameRegex.matches(fn.name) && hasDecode && !PropertyChecks.hasRoundtrip(fn.name, testCorpus)) {
            findings +=
                fnFinding(
                    RuleId.R01,
                    source,
                    fn,
                    "Encode/decode pair '${fn.name}' lacks a roundtrip property test (${source.lang.framework}).",
                )
        }
        if (normalizeNameRegex.matches(fn.name.lowercase()) && !PropertyChecks.hasIdempotence(fn.name, testCorpus)) {
            findings +=
                fnFinding(
                    RuleId.R02,
                    source,
                    fn,
                    "Normalization function '${fn.name}' lacks an idempotence property test f(f(x)) == f(x).",
                )
        }
        if (sortNameRegex.matches(fn.name) && !PropertyChecks.hasSort(fn.name, testCorpus)) {
            findings +=
                fnFinding(
                    RuleId.R03,
                    source,
                    fn,
                    "Sorting function '${fn.name}' lacks ordering and permutation property tests.",
                )
        }
        return findings
    }

    private fun fnFinding(
        rule: RuleId,
        source: ParsedSourceFile,
        fn: DeclaredFunction,
        message: String,
    ): Finding =
        Finding(
            ruleId = rule,
            severity = rule.defaultSeverity,
            file = source.path,
            line = fn.line,
            symbol = fn.name,
            message = message,
        )

    private fun inspectPropertySmells(source: ParsedSourceFile): List<Finding> {
        val lines = source.content.lines()
        val findings = mutableListOf<Finding>()
        var inPropertyBlock = false
        var currentPropertySymbol = "property"
        var propertyStartLine = 1
        var sawMeaningfulAssertion = false
        var awaitingFunction = false
        lines.forEachIndexed { index, line ->
            val lineNumber = index + 1
            val fnMatch = funDeclRegex.find(line)
            if (fnMatch != null) {
                if (awaitingFunction) {
                    awaitingFunction = false
                } else if (inPropertyBlock) {
                    if (!sawMeaningfulAssertion) {
                        findings += trivialFinding(source.path, propertyStartLine, currentPropertySymbol)
                    }
                    inPropertyBlock = false
                }
                currentPropertySymbol = fnMatch.groupValues[1]
            }
            if (PropertyChecks.propertyMarkerRegex.containsMatchIn(line)) {
                inPropertyBlock = true
                awaitingFunction = fnMatch == null
                propertyStartLine = lineNumber
                sawMeaningfulAssertion = false
            }
            if (constantGeneratorRegex.containsMatchIn(line)) {
                findings +=
                    Finding(
                        ruleId = RuleId.R04,
                        severity = RuleId.R04.defaultSeverity,
                        file = source.path,
                        line = lineNumber,
                        symbol = currentPropertySymbol,
                        message = "Property test or generator '$currentPropertySymbol' uses a constant generator.",
                    )
            }
            if (inPropertyBlock && trivialAssertionRegex.containsMatchIn(line)) {
                findings += trivialFinding(source.path, lineNumber, currentPropertySymbol)
                sawMeaningfulAssertion = true
            } else if (inPropertyBlock && PropertyChecks.hasNonTrivialAssertion(line)) {
                sawMeaningfulAssertion = true
            }
        }
        if (inPropertyBlock && !sawMeaningfulAssertion) {
            findings += trivialFinding(source.path, propertyStartLine, currentPropertySymbol)
        }
        return findings.distinct()
    }

    private fun trivialFinding(
        path: String,
        line: Int,
        symbol: String,
    ): Finding =
        Finding(
            ruleId = RuleId.R05,
            severity = RuleId.R05.defaultSeverity,
            file = path,
            line = line,
            symbol = symbol,
            message = "Property test '$symbol' has a trivial or missing assertion.",
        )
}

internal data class ParsedSourceFile(
    val path: String,
    val lang: SourceLanguage,
    val content: String,
) {
    fun isTestFile(): Boolean {
        val lower = path.lowercase()
        return lower.contains("test") ||
            lower.contains("spec") ||
            lower.endsWith("_test.go") ||
            propertyAnnotationsPresent()
    }

    private fun propertyAnnotationsPresent(): Boolean =
        content.contains("@Property") || content.contains("rapid.Check") || content.contains("Prop.ForAll")
}

internal data class DeclaredFunction(
    val name: String,
    val line: Int,
)
