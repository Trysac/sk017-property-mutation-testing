package io.github.trysac.property_mutation_testing

import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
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

    private val funDeclRegex = Regex(
        """(?:fun|func|public\s+[\w<>\[\],?]+|internal\s+[\w<>\[\],?]+|static\s+[\w<>\[\],?]+)\s+([A-Za-z0-9_]+)\s*\(""",
    )

    private val encodeNameRegex = Regex("""^(?:encode|serialize|marshal|toJson|toBytes)([A-Z0-9_]\w*)?$""", RegexOption.IGNORE_CASE)
    private val decodeNameRegex = Regex("""^(?:decode|deserialize|unmarshal|fromJson|fromBytes)([A-Z0-9_]\w*)?$""", RegexOption.IGNORE_CASE)
    private val normalizeNameRegex = Regex("""^(?:normalize|canonicalize|sanitize|clean| slugify\w*)[A-Za-z0-9_]*$""")
    private val sortNameRegex = Regex("""^(?:sort|orderBy|quicksort|mergesort)[A-Za-z0-9_]*$""", RegexOption.IGNORE_CASE)

    private val propertyMarkerRegex = Regex(
        """(@Property\b|rapid\.Check\b|Prop\.ForAll\b|@QuickCheck\b|checkAll\s*\(|forAll\s*\()""",
    )

    private val constantGeneratorRegex = Regex(
        """(Arbitraries\.just\s*\(|Gen\.Constant\s*\(|rapid\.Just\s*\(|Arb\.constant\s*\(|alwaysReturnsConstant\s*\(|return\s+1\b\s*;?\s*//\s*constant-generator|Generator\.constant\s*\()""",
    )

    private val trivialAssertionRegex = Regex(
        """(assertTrue\s*\(\s*true\s*\)|assertEquals\s*\(\s*([A-Za-z0-9_]+)\s*,\s*\2\s*\)|Assert\.True\s*\(\s*true\s*\)|return\s+true\s*//\s*trivial)""",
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
            throw UsageException("PATH_NOT_FOUND", "Input path does not exist: $target")
        }
        val files = collectFiles(target, explicitLang)
        if (files.isEmpty()) {
            throw UsageException("NO_SOURCE_FILES", "No supported source files found under: $target")
        }
        val parsedFiles = files.map { file ->
            val size = Files.size(file)
            if (size > MAX_FILE_BYTES) {
                throw UsageException("FILE_TOO_LARGE", "Source file exceeds $MAX_FILE_BYTES bytes: ${file.name}")
            }
            val rel = relativeDisplayPath(target, file)
            val lang = explicitLang ?: SourceLanguage.fromFileName(file.name) ?: SourceLanguage.KOTLIN
            ParsedSourceFile(rel, lang, file.readText().replace("\r\n", "\n"))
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
        val lines = source.content.lines()
        val declaredFunctions = mutableListOf<DeclaredFunction>()
        lines.forEachIndexed { idx, line ->
            for (match in funDeclRegex.findAll(line)) {
                val name = match.groupValues[1]
                declaredFunctions += DeclaredFunction(name, idx + 1)
            }
        }
        val findings = mutableListOf<Finding>()
        val hasDecodeInFile = declaredFunctions.any { decodeNameRegex.matches(it.name) }
        val hasDecodeInCorpus = testCorpus.contains(Regex("""\b(decode|deserialize|unmarshal|fromJson|fromBytes)\w*""", RegexOption.IGNORE_CASE))
        for (fn in declaredFunctions) {
            if (encodeNameRegex.matches(fn.name) && (hasDecodeInFile || hasDecodeInCorpus)) {
                if (!hasRoundtripProperty(fn.name, testCorpus)) {
                    findings += Finding(
                        ruleId = RuleId.R01,
                        severity = RuleId.R01.defaultSeverity,
                        file = source.path,
                        line = fn.line,
                        symbol = fn.name,
                        message = "Encode/decode pair '${fn.name}' lacks a roundtrip property test (${source.lang.framework}).",
                    )
                }
            }
            if (normalizeNameRegex.matches(fn.name.lowercase()) && !hasIdempotenceProperty(fn.name, testCorpus)) {
                findings += Finding(
                    ruleId = RuleId.R02,
                    severity = RuleId.R02.defaultSeverity,
                    file = source.path,
                    line = fn.line,
                    symbol = fn.name,
                    message = "Normalization function '${fn.name}' lacks an idempotence property test f(f(x)) == f(x).",
                )
            }
            if (sortNameRegex.matches(fn.name) && !hasSortProperty(fn.name, testCorpus)) {
                findings += Finding(
                    ruleId = RuleId.R03,
                    severity = RuleId.R03.defaultSeverity,
                    file = source.path,
                    line = fn.line,
                    symbol = fn.name,
                    message = "Sorting function '${fn.name}' lacks ordering and permutation property tests.",
                )
            }
        }
        return findings
    }

    private fun inspectPropertySmells(source: ParsedSourceFile): List<Finding> {
        val lines = source.content.lines()
        val findings = mutableListOf<Finding>()
        var inPropertyBlock = false
        var currentPropertySymbol = "property"
        var propertyStartLine = 1
        var sawMeaningfulAssertion = false
        lines.forEachIndexed { index, line ->
            val lineNumber = index + 1
            funDeclRegex.find(line)?.let { match ->
                if (inPropertyBlock && !sawMeaningfulAssertion) {
                    findings += trivialFinding(source.path, propertyStartLine, currentPropertySymbol)
                }
                currentPropertySymbol = match.groupValues[1]
                if (inPropertyBlock) {
                    inPropertyBlock = false
                }
            }
            if (propertyMarkerRegex.containsMatchIn(line)) {
                inPropertyBlock = true
                propertyStartLine = lineNumber
                sawMeaningfulAssertion = false
            }
            if (constantGeneratorRegex.containsMatchIn(line)) {
                findings += Finding(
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
            } else if (inPropertyBlock && hasNonTrivialAssertion(line)) {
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

    private fun hasNonTrivialAssertion(line: String): Boolean =
        line.contains("assertEquals") ||
            line.contains("assertThat") ||
            line.contains("assertTrue") ||
            line.contains("assertFalse") ||
            line.contains("Assert.") ||
            line.contains("t.Fatal") ||
            line.contains("t.Error") ||
            line.contains(".Should()")

    private fun hasRoundtripProperty(
        encodeFn: String,
        corpus: String,
    ): Boolean {
        if (!propertyMarkerRegex.containsMatchIn(corpus)) {
            return false
        }
        val nestedCall = Regex("""(decode|deserialize|unmarshal|fromJson|fromBytes)\w*\s*\(\s*$encodeFn\s*\(""", RegexOption.IGNORE_CASE)
        val roundtripName = Regex("""roundtrip|roundTrip|ida_y_vuelta""", RegexOption.IGNORE_CASE)
        return nestedCall.containsMatchIn(corpus) || (corpus.contains(encodeFn) && roundtripName.containsMatchIn(corpus))
    }

    private fun hasIdempotenceProperty(
        fnName: String,
        corpus: String,
    ): Boolean {
        if (!propertyMarkerRegex.containsMatchIn(corpus)) {
            return false
        }
        val nested = Regex("""$fnName\s*\(\s*$fnName\s*\(""")
        val idempKeyword = Regex("""idempoten""", RegexOption.IGNORE_CASE)
        return nested.containsMatchIn(corpus) || (corpus.contains(fnName) && idempKeyword.containsMatchIn(corpus))
    }

    private fun hasSortProperty(
        fnName: String,
        corpus: String,
    ): Boolean {
        if (!propertyMarkerRegex.containsMatchIn(corpus)) {
            return false
        }
        val hasFn = corpus.contains(fnName)
        val hasOrderCheck = corpus.contains("<=") || corpus.contains("isOrdered") || corpus.contains("zipWithNext")
        val hasPermCheck = corpus.contains("size") || corpus.contains("len(") || corpus.contains("Count") || corpus.contains("permutation")
        return hasFn && hasOrderCheck && hasPermCheck
    }

    private fun collectFiles(
        target: Path,
        explicitLang: SourceLanguage?,
    ): List<Path> {
        if (target.isRegularFile()) {
            return listOf(target)
        }
        if (!target.isDirectory()) {
            throw UsageException("INVALID_PATH", "Unsupported path type: $target")
        }
        val collected = mutableListOf<Path>()
        Files.walk(target, MAX_DIRECTORY_DEPTH).use { stream ->
            val iterator = stream.iterator()
            while (iterator.hasNext()) {
                val path = iterator.next()
                if (path.isRegularFile() && matchesLanguage(path, explicitLang)) {
                    collected += path
                    if (collected.size > MAX_FILES_ANALYZED) {
                        throw UsageException("TOO_MANY_FILES", "Directory exceeds maximum of $MAX_FILES_ANALYZED source files")
                    }
                }
            }
        }
        return collected.sortedBy { relativeDisplayPath(target, it) }
    }

    private fun matchesLanguage(
        file: Path,
        explicitLang: SourceLanguage?,
    ): Boolean {
        val inferred = SourceLanguage.fromFileName(file.name) ?: return false
        return explicitLang == null || explicitLang == inferred
    }

    private fun relativeDisplayPath(
        root: Path,
        file: Path,
    ): String =
        if (root == file) {
            file.name
        } else {
            root.relativize(file).toString().replace('\\', '/')
        }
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

private data class DeclaredFunction(
    val name: String,
    val line: Int,
)
