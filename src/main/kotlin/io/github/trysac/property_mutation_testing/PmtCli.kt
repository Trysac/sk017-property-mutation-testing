package io.github.trysac.property_mutation_testing

import java.nio.file.Paths

/**
 * Command-line interface for `property-mutation-testing` (`pmt`).
 *
 * Exit codes:
 * - `0`: No findings.
 * - `1`: One or more findings (or score below threshold).
 * - `2`: Usage error or corrupt input.
 */
public object PmtCli {
    /** Exit code when no findings are reported. */
    public const val EXIT_OK: Int = 0

    /** Exit code when findings are reported. */
    public const val EXIT_FINDINGS: Int = 1

    /** Exit code when arguments or input files are invalid. */
    public const val EXIT_USAGE: Int = 2

    /**
     * Executes the CLI with [args] and returns a deterministic [CliExecutionResult] without calling `System.exit`.
     */
    public fun execute(args: List<String>): CliExecutionResult =
        try {
            dispatch(args)
        } catch (err: PmtException) {
            CliExecutionResult(
                exitCode = EXIT_USAGE,
                output = "ERROR [${err.code}]: ${err.message}",
                findings = emptyList(),
            )
        }

    private fun dispatch(args: List<String>): CliExecutionResult {
        val cleaned = if (args.firstOrNull() == "pmt") args.drop(1) else args
        if (cleaned.isEmpty()) {
            usageError("MISSING_COMMAND", "Usage: pmt <props|config|mutants> [options]")
        }
        val rest = cleaned.drop(1)
        return when (val cmd = cleaned.first()) {
            "props" -> {
                runProps(rest)
            }

            "config" -> {
                runConfig(rest)
            }

            "mutants" -> {
                runMutants(rest)
            }

            "--help", "-h", "help" -> {
                CliExecutionResult(
                    exitCode = EXIT_OK,
                    output = helpText(),
                    findings = emptyList(),
                )
            }

            else -> {
                usageError("UNKNOWN_COMMAND", "Unknown subcommand: $cmd")
            }
        }
    }

    private fun runProps(args: List<String>): CliExecutionResult {
        val parsed = parseArgs(args, setOf("--lang", "--format"), "Unknown flag for props", allowPositional = true)
        val lang = parsed.flags["--lang"]?.let { SourceLanguage.fromCli(it) }
        val format = formatOf(parsed)
        val resolved =
            parsed.positional.firstOrNull()
                ?: usageError(
                    "MISSING_SRC",
                    "Usage: pmt props <src> [--lang kotlin|java|go|csharp] [--format json|md]",
                )
        val findings = PropsAnalyzer.analyze(Paths.get(resolved), lang)
        val rendered = ReportFormatter.formatProps(findings, format)
        val code = if (findings.isEmpty()) EXIT_OK else EXIT_FINDINGS
        return CliExecutionResult(code, rendered, findings)
    }

    private fun runConfig(args: List<String>): CliExecutionResult {
        val parsed =
            parseArgs(
                args,
                setOf("--tool", "--threshold", "--format"),
                "Unknown option for config",
                allowPositional = false,
            )
        val threshold = thresholdOf(parsed)
        val format = formatOf(parsed)
        val tool =
            parsed.flags["--tool"]?.let { MutationTool.fromCli(it) }
                ?: usageError(
                    "MISSING_TOOL",
                    "Usage: pmt config --tool pit|stryker|go-mutesting [--format json|md]",
                )
        val result = ConfigGenerator.generate(tool, threshold)
        val rendered = ReportFormatter.formatConfig(result, format)
        return CliExecutionResult(EXIT_OK, rendered, emptyList())
    }

    private fun runMutants(args: List<String>): CliExecutionResult {
        val parsed =
            parseArgs(
                args,
                setOf("--report", "--threshold", "--format"),
                "Unknown option for mutants",
                allowPositional = false,
            )
        val threshold = thresholdOf(parsed)
        val format = formatOf(parsed)
        val report =
            parsed.flags["--report"]
                ?: usageError(
                    "MISSING_REPORT",
                    "Usage: pmt mutants --report <file> [--threshold 70] [--format json|md]",
                )
        val result = MutantsAnalyzer.analyzeReport(Paths.get(report), threshold)
        val rendered = ReportFormatter.formatMutants(result, format)
        val code = if (result.findings.isEmpty()) EXIT_OK else EXIT_FINDINGS
        return CliExecutionResult(code, rendered, result.findings)
    }

    private fun formatOf(parsed: ParsedArgs): OutputFormat =
        parsed.flags["--format"]?.let { OutputFormat.fromCli(it) } ?: OutputFormat.MARKDOWN

    private fun thresholdOf(parsed: ParsedArgs): Int =
        parsed.flags["--threshold"]?.let {
            it.toIntOrNull() ?: usageError("INVALID_THRESHOLD", "Invalid integer threshold: $it")
        } ?: ConfigGenerator.DEFAULT_THRESHOLD

    private fun parseArgs(
        args: List<String>,
        flags: Set<String>,
        unknownMessage: String,
        allowPositional: Boolean,
    ): ParsedArgs {
        val positional = mutableListOf<String>()
        val values = mutableMapOf<String, String>()
        var idx = 0
        while (idx < args.size) {
            val token = args[idx]
            when {
                token in flags -> {
                    idx++
                    values[token] = args.getOrNull(idx) ?: usageError("MISSING_ARG", "Missing value for $token")
                }

                token.startsWith("-") || !allowPositional -> {
                    usageError("UNKNOWN_FLAG", "$unknownMessage: $token")
                }

                positional.isNotEmpty() -> {
                    usageError("EXTRA_ARG", "Unexpected extra positional argument: $token")
                }

                else -> {
                    positional.add(token)
                }
            }
            idx++
        }
        return ParsedArgs(positional, values)
    }

    private fun helpText(): String =
        """
        property-mutation-testing (pmt)
        Usage:
          pmt props <src> [--lang kotlin|java|go|csharp] [--format json|md]
          pmt config --tool pit|stryker|go-mutesting [--threshold 70] [--format json|md]
          pmt mutants --report <file> [--threshold 70] [--format json|md]
        """.trimIndent()
}

private data class ParsedArgs(
    val positional: List<String>,
    val flags: Map<String, String>,
)
