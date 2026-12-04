package io.github.trysac.property_mutation_testing

/**
 * Supported output formats for the CLI.
 *
 * @property cliName Lowercase identifier passed to `--format`.
 */
public enum class OutputFormat(
    public val cliName: String,
) {
    /** Structured JSON output. */
    JSON("json"),

    /** Human-readable Markdown output. */
    MARKDOWN("md"),
    ;

    /** Parsing helpers. */
    public companion object {
        /**
         * Parses a CLI format name (`json` or `md`).
         *
         * @throws UsageException when [raw] is not a recognized format.
         */
        public fun fromCli(raw: String): OutputFormat =
            entries.firstOrNull { it.cliName == raw.lowercase() }
                ?: throw UsageException("INVALID_FORMAT", "Unsupported format: $raw")
    }
}

/**
 * Supported source languages for `pmt props`.
 *
 * @property cliName Lowercase identifier passed to `--lang`.
 * @property framework Recommended property-based testing library for the ecosystem.
 */
public enum class SourceLanguage(
    public val cliName: String,
    public val framework: String,
) {
    /** Kotlin source files analyzed for jqwik properties. */
    KOTLIN("kotlin", "jqwik"),

    /** Java source files analyzed for jqwik properties. */
    JAVA("java", "jqwik"),

    /** Go source files analyzed for rapid properties. */
    GO("go", "rapid"),

    /** C# source files analyzed for FsCheck properties. */
    CSHARP("csharp", "FsCheck"),
    ;

    /** Parsing helpers. */
    public companion object {
        /**
         * Parses a CLI language name (`kotlin`, `java`, `go`, `csharp`).
         *
         * @throws UsageException when [raw] is not supported.
         */
        public fun fromCli(raw: String): SourceLanguage =
            entries.firstOrNull { it.cliName == raw.lowercase() }
                ?: throw UsageException("INVALID_LANG", "Unsupported language: $raw")

        /**
         * Infers the source language from a file path extension, or returns null if unknown.
         */
        public fun fromFileName(fileName: String): SourceLanguage? {
            val lower = fileName.lowercase()
            return when {
                lower.endsWith(".kt") -> KOTLIN
                lower.endsWith(".java") -> JAVA
                lower.endsWith(".go") -> GO
                lower.endsWith(".cs") -> CSHARP
                else -> null
            }
        }
    }
}

/**
 * Supported mutation testing tools for `pmt config`.
 *
 * @property cliName Lowercase identifier passed to `--tool`.
 * @property ecosystem Target language ecosystem.
 * @property configFileName Recommended configuration file path.
 */
public enum class MutationTool(
    public val cliName: String,
    public val ecosystem: String,
    public val configFileName: String,
) {
    /** PIT mutation testing for JVM projects. */
    PIT("pit", "jvm", "build.gradle.kts"),

    /** Stryker.NET mutation testing for .NET projects. */
    STRYKER("stryker", "dotnet", "stryker-config.json"),

    /** go-mutesting for Go packages. */
    GO_MUTESTING("go-mutesting", "go", "mutesting.sh"),
    ;

    /** Parsing helpers. */
    public companion object {
        /**
         * Parses a CLI tool identifier (`pit`, `stryker`, `go-mutesting`).
         *
         * @throws UsageException when [raw] is not supported.
         */
        public fun fromCli(raw: String): MutationTool =
            entries.firstOrNull { it.cliName == raw.lowercase() }
                ?: throw UsageException("INVALID_TOOL", "Unsupported mutation tool: $raw")
    }
}

/**
 * Severity level of a rule finding.
 *
 * @property label Lowercase string serialized in reports.
 */
public enum class Severity(
    public val label: String,
) {
    /** Error finding that fails the quality gate. */
    ERROR("error"),

    /** Warning finding that highlights missing properties or surviving mutants. */
    WARNING("warning"),
}

/**
 * Rule definitions for `SK017`.
 *
 * @property id Stable rule identifier (`SK017-R01` through `SK017-R10`).
 * @property title Short summary of the rule.
 * @property defaultSeverity Default severity assigned to findings of this rule.
 */
public enum class RuleId(
    public val id: String,
    public val title: String,
    public val defaultSeverity: Severity,
) {
    /** Pair of encode/decode functions without a roundtrip property test. */
    R01("SK017-R01", "Encode/decode pair without roundtrip property test", Severity.WARNING),

    /** Normalization function without an idempotence property test. */
    R02("SK017-R02", "Normalization function without idempotence property test", Severity.WARNING),

    /** Sorting function without ordering and permutation property tests. */
    R03("SK017-R03", "Sorting function without ordering and permutation property test", Severity.WARNING),

    /** Property test using a constant generator. */
    R04("SK017-R04", "Property test with constant generator", Severity.ERROR),

    /** Trivial property test with tautological or missing assertion. */
    R05("SK017-R05", "Trivial property test assertion", Severity.ERROR),

    /** Surviving mutant in a conditional boundary. */
    R06("SK017-R06", "Surviving mutant in conditional boundary", Severity.WARNING),

    /** Surviving mutant in a return value. */
    R07("SK017-R07", "Surviving mutant in return value", Severity.WARNING),

    /** Mutant on uncovered code. */
    R08("SK017-R08", "Mutant without test coverage", Severity.WARNING),

    /** Overall mutation score below configured threshold. */
    R09("SK017-R09", "Mutation score below threshold", Severity.ERROR),

    /** Candidate equivalent mutant flagged for human triage. */
    R10("SK017-R10", "Candidate equivalent mutant requires review", Severity.WARNING),
}

/**
 * Single static or mutation analysis finding.
 *
 * @property ruleId Rule identifier.
 * @property severity Finding severity.
 * @property file Relative file path where the finding was detected.
 * @property line One-based line number.
 * @property symbol Function, method, or mutator name associated with the finding.
 * @property message Actionable explanation.
 */
public data class Finding(
    public val ruleId: RuleId,
    public val severity: Severity,
    public val file: String,
    public val line: Int,
    public val symbol: String,
    public val message: String,
) : Comparable<Finding> {
    override fun compareTo(other: Finding): Int =
        compareValuesBy(
            this,
            other,
            { it.ruleId.id },
            { it.file },
            { it.line },
            { it.symbol },
            { it.message },
        )
}

/**
 * Status of an individual mutant in a mutation testing report.
 */
public enum class MutantStatus {
    /** Mutant was detected and killed by tests. */
    KILLED,

    /** Mutant survived test execution. */
    SURVIVED,

    /** Mutant was not covered by any test. */
    NO_COVERAGE,
}

/**
 * Normalized representation of a single mutant from PIT, Stryker.NET, or go-mutesting.
 *
 * @property file Source file path.
 * @property line One-based source line number.
 * @property mutator Name of the mutator or operator.
 * @property method Target method or function name.
 * @property status Outcome of the mutant.
 * @property description Human-readable description of the mutation.
 * @property equivalentCandidate True when heuristics flag this surviving mutant as potentially equivalent.
 */
public data class MutantRecord(
    public val file: String,
    public val line: Int,
    public val mutator: String,
    public val method: String,
    public val status: MutantStatus,
    public val description: String,
    public val equivalentCandidate: Boolean = false,
)

/**
 * Summary of a mutation report analysis.
 *
 * @property tool Tool that produced the report.
 * @property totalMutants Total mutants evaluated.
 * @property killedMutants Count of killed mutants.
 * @property survivedMutants Count of surviving mutants.
 * @property noCoverageMutants Count of uncovered mutants.
 * @property scorePercent Integer mutation score percentage (0..100).
 * @property threshold Configured minimum score percentage.
 * @property findings Sorted findings derived from the report.
 */
public data class MutationAnalysisResult(
    public val tool: MutationTool,
    public val totalMutants: Int,
    public val killedMutants: Int,
    public val survivedMutants: Int,
    public val noCoverageMutants: Int,
    public val scorePercent: Int,
    public val threshold: Int,
    public val findings: List<Finding>,
)

/**
 * Result of running `pmt config`.
 *
 * @property tool Target mutation tool.
 * @property fileName Recommended configuration file name.
 * @property snippet Ready-to-use configuration snippet.
 */
public data class ToolConfigResult(
    public val tool: MutationTool,
    public val fileName: String,
    public val snippet: String,
)

/**
 * Complete result of a CLI execution.
 *
 * @property exitCode Process exit code (`0`, `1`, or `2`).
 * @property output Rendered stdout content.
 * @property findings Sorted list of findings produced during the run.
 */
public data class CliExecutionResult(
    public val exitCode: Int,
    public val output: String,
    public val findings: List<Finding>,
)
