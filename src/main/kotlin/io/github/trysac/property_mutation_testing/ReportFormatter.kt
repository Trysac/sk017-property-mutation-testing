package io.github.trysac.property_mutation_testing

/**
 * Renders analysis and configuration outputs in deterministic JSON or Markdown.
 */
public object ReportFormatter {
    /**
     * Formats findings from `pmt props`.
     */
    public fun formatProps(
        findings: List<Finding>,
        format: OutputFormat,
    ): String {
        val sorted = findings.sorted()
        return when (format) {
            OutputFormat.JSON -> buildPropsJson(sorted)
            OutputFormat.MARKDOWN -> buildPropsMarkdown(sorted)
        }
    }

    /**
     * Formats a [ToolConfigResult] from `pmt config`.
     */
    public fun formatConfig(
        config: ToolConfigResult,
        format: OutputFormat,
    ): String =
        when (format) {
            OutputFormat.JSON -> {
                buildString {
                    append("{\n")
                    append("  \"command\": \"config\",\n")
                    append("  \"tool\": \"${escapeJson(config.tool.cliName)}\",\n")
                    append("  \"ecosystem\": \"${escapeJson(config.tool.ecosystem)}\",\n")
                    append("  \"fileName\": \"${escapeJson(config.fileName)}\",\n")
                    append("  \"snippet\": \"${escapeJson(config.snippet)}\"\n")
                    append("}")
                }
            }

            OutputFormat.MARKDOWN -> {
                buildString {
                    append("# Mutation Tool Configuration: ${config.tool.cliName}\n\n")
                    append("- **Ecosystem**: `${config.tool.ecosystem}`\n")
                    append("- **Target file**: `${config.fileName}`\n\n")
                    append("```\n")
                    append(config.snippet)
                    append("\n```")
                }
            }
        }

    /**
     * Formats a [MutationAnalysisResult] from `pmt mutants`.
     */
    public fun formatMutants(
        result: MutationAnalysisResult,
        format: OutputFormat,
    ): String =
        when (format) {
            OutputFormat.JSON -> buildMutantsJson(result)
            OutputFormat.MARKDOWN -> buildMutantsMarkdown(result)
        }

    private fun buildPropsJson(findings: List<Finding>): String =
        buildString {
            append("{\n")
            append("  \"command\": \"props\",\n")
            append("  \"totalFindings\": ${findings.size},\n")
            append("  \"findings\": [")
            if (findings.isNotEmpty()) {
                append("\n")
                findings.forEachIndexed { idx, finding ->
                    append(renderFindingJson(finding, "    "))
                    if (idx < findings.lastIndex) {
                        append(",")
                    }
                    append("\n")
                }
                append("  ]")
            } else {
                append("]")
            }
            append("\n}")
        }

    private fun buildPropsMarkdown(findings: List<Finding>): String =
        buildString {
            append("# Property Analysis Report\n\n")
            append("- **Total findings**: ${findings.size}\n\n")
            if (findings.isEmpty()) {
                append("No property findings detected.")
            } else {
                append("| Rule | Severity | Location | Symbol | Message |\n")
                append("| --- | --- | --- | --- | --- |\n")
                findings.forEach { f ->
                    append(
                        "| ${f.ruleId.id} | ${f.severity.label} | ${f.file}:${f.line} | `${f.symbol}` | ${f.message} |\n",
                    )
                }
            }
        }.trimEnd()

    private fun buildMutantsJson(result: MutationAnalysisResult): String =
        buildString {
            val sorted = result.findings.sorted()
            append("{\n")
            append("  \"command\": \"mutants\",\n")
            append("  \"tool\": \"${escapeJson(result.tool.cliName)}\",\n")
            append("  \"totalMutants\": ${result.totalMutants},\n")
            append("  \"killedMutants\": ${result.killedMutants},\n")
            append("  \"survivedMutants\": ${result.survivedMutants},\n")
            append("  \"noCoverageMutants\": ${result.noCoverageMutants},\n")
            append("  \"scorePercent\": ${result.scorePercent},\n")
            append("  \"threshold\": ${result.threshold},\n")
            append("  \"findings\": [")
            if (sorted.isNotEmpty()) {
                append("\n")
                sorted.forEachIndexed { idx, finding ->
                    append(renderFindingJson(finding, "    "))
                    if (idx < sorted.lastIndex) {
                        append(",")
                    }
                    append("\n")
                }
                append("  ]")
            } else {
                append("]")
            }
            append("\n}")
        }

    private fun buildMutantsMarkdown(result: MutationAnalysisResult): String =
        buildString {
            val sorted = result.findings.sorted()
            append("# Mutation Triage Report\n\n")
            append("- **Tool**: `${result.tool.cliName}`\n")
            append("- **Score**: ${result.scorePercent}% (threshold: ${result.threshold}%)\n")
            append("- **Mutants**: ${result.totalMutants} total, ${result.killedMutants} killed, ")
            append("${result.survivedMutants} survived, ${result.noCoverageMutants} uncovered\n\n")
            if (sorted.isEmpty()) {
                append("No surviving mutant findings.")
            } else {
                append("| Rule | Severity | Location | Symbol | Message |\n")
                append("| --- | --- | --- | --- | --- |\n")
                sorted.forEach { f ->
                    append(
                        "| ${f.ruleId.id} | ${f.severity.label} | ${f.file}:${f.line} | `${f.symbol}` | ${f.message} |\n",
                    )
                }
            }
        }.trimEnd()

    private fun renderFindingJson(
        finding: Finding,
        indent: String,
    ): String =
        buildString {
            append("$indent{\n")
            append("$indent  \"ruleId\": \"${finding.ruleId.id}\",\n")
            append("$indent  \"severity\": \"${finding.severity.label}\",\n")
            append("$indent  \"file\": \"${escapeJson(finding.file)}\",\n")
            append("$indent  \"line\": ${finding.line},\n")
            append("$indent  \"symbol\": \"${escapeJson(finding.symbol)}\",\n")
            append("$indent  \"message\": \"${escapeJson(finding.message)}\"\n")
            append("$indent}")
        }

    internal fun escapeJson(raw: String): String =
        buildString(raw.length) {
            for (ch in raw) {
                when (ch) {
                    '"' -> append("\\\"")
                    '\\' -> append("\\\\")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> append(ch)
                }
            }
        }
}
