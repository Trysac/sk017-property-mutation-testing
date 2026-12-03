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
        if (args.isEmpty()) {
            throw UsageException("MISSING_COMMAND", "Usage: pmt <props|config|mutants> [options]")
        }
        val cleaned = if (args.first() == "pmt") args.drop(1) else args
        if (cleaned.isEmpty()) {
            throw UsageException("MISSING_COMMAND", "Usage: pmt <props|config|mutants> [options]")
        }
        return when (val cmd = cleaned.first()) {
            "props" -> {
                runProps(cleaned.drop(1))
            }

            "config" -> {
                runConfig(cleaned.drop(1))
            }

            "mutants" -> {
                runMutants(cleaned.drop(1))
            }

            "--help", "-h", "help" -> {
                CliExecutionResult(
                    exitCode = EXIT_OK,
                    output = helpText(),
                    findings = emptyList(),
                )
            }

            else -> {
                throw UsageException("UNKNOWN_COMMAND", "Unknown subcommand: $cmd")
            }
        }
    }

    private fun runProps(args: List<String>): CliExecutionResult {
        var targetPath: String? = null
        var lang: SourceLanguage? = null
        var format = OutputFormat.MARKDOWN
        var idx = 0
        while (idx < args.size) {
            when (val token = args[idx]) {
                "--lang" -> {
                    idx++
                    val value = args.getOrNull(idx) ?: throw UsageException("MISSING_ARG", "Missing value for --lang")
                    lang = SourceLanguage.fromCli(value)
                }

                "--format" -> {
                    idx++
                    val value = args.getOrNull(idx) ?: throw UsageException("MISSING_ARG", "Missing value for --format")
                    format = OutputFormat.fromCli(value)
                }

                else -> {
                    if (token.startsWith("-")) {
                        throw UsageException("UNKNOWN_FLAG", "Unknown flag for props: $token")
                    }
                    if (targetPath != null) {
                        throw UsageException("EXTRA_ARG", "Unexpected extra positional argument: $token")
                    }
                    targetPath = token
                }
            }
            idx++
        }
        val resolved =
            targetPath
                ?: throw UsageException(
                    "MISSING_SRC",
                    "Usage: pmt props <src> [--lang kotlin|java|go|csharp] [--format json|md]",
                )
        val findings = PropsAnalyzer.analyze(Paths.get(resolved), lang)
        val rendered = ReportFormatter.formatProps(findings, format)
        val code = if (findings.isEmpty()) EXIT_OK else EXIT_FINDINGS
        return CliExecutionResult(code, rendered, findings)
    }

    private fun runConfig(args: List<String>): CliExecutionResult {
        var tool: MutationTool? = null
        var threshold = ConfigGenerator.DEFAULT_THRESHOLD
        var format = OutputFormat.MARKDOWN
        var idx = 0
        while (idx < args.size) {
            when (val token = args[idx]) {
                "--tool" -> {
                    idx++
                    val value = args.getOrNull(idx) ?: throw UsageException("MISSING_ARG", "Missing value for --tool")
                    tool = MutationTool.fromCli(value)
                }

                "--threshold" -> {
                    idx++
                    val value =
                        args.getOrNull(idx) ?: throw UsageException("MISSING_ARG", "Missing value for --threshold")
                    threshold =
                        value.toIntOrNull()
                            ?: throw UsageException("INVALID_THRESHOLD", "Invalid integer threshold: $value")
                }

                "--format" -> {
                    idx++
                    val value = args.getOrNull(idx) ?: throw UsageException("MISSING_ARG", "Missing value for --format")
                    format = OutputFormat.fromCli(value)
                }

                else -> {
                    throw UsageException("UNKNOWN_FLAG", "Unknown option for config: $token")
                }
            }
            idx++
        }
        val resolvedTool =
            tool
                ?: throw UsageException(
                    "MISSING_TOOL",
                    "Usage: pmt config --tool pit|stryker|go-mutesting [--format json|md]",
                )
        val result = ConfigGenerator.generate(resolvedTool, threshold)
        val rendered = ReportFormatter.formatConfig(result, format)
        return CliExecutionResult(EXIT_OK, rendered, emptyList())
    }

    private fun runMutants(args: List<String>): CliExecutionResult {
        var reportFile: String? = null
        var threshold = ConfigGenerator.DEFAULT_THRESHOLD
        var format = OutputFormat.MARKDOWN
        var idx = 0
        while (idx < args.size) {
            when (val token = args[idx]) {
                "--report" -> {
                    idx++
                    reportFile =
                        args.getOrNull(idx) ?: throw UsageException("MISSING_ARG", "Missing value for --report")
                }

                "--threshold" -> {
                    idx++
                    val value =
                        args.getOrNull(idx) ?: throw UsageException("MISSING_ARG", "Missing value for --threshold")
                    threshold =
                        value.toIntOrNull()
                            ?: throw UsageException("INVALID_THRESHOLD", "Invalid integer threshold: $value")
                }

                "--format" -> {
                    idx++
                    val value = args.getOrNull(idx) ?: throw UsageException("MISSING_ARG", "Missing value for --format")
                    format = OutputFormat.fromCli(value)
                }

                else -> {
                    throw UsageException("UNKNOWN_FLAG", "Unknown option for mutants: $token")
                }
            }
            idx++
        }
        val resolvedReport =
            reportFile
                ?: throw UsageException(
                    "MISSING_REPORT",
                    "Usage: pmt mutants --report <file> [--threshold 70] [--format json|md]",
                )
        val result = MutantsAnalyzer.analyzeReport(Paths.get(resolvedReport), threshold)
        val rendered = ReportFormatter.formatMutants(result, format)
        val code = if (result.findings.isEmpty()) EXIT_OK else EXIT_FINDINGS
        return CliExecutionResult(code, rendered, result.findings)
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
