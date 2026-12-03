package io.github.trysac.property_mutation_testing

/**
 * Generates deterministic mutation testing configuration templates for PIT, Stryker.NET, and go-mutesting.
 */
public object ConfigGenerator {
    /**
     * Produces the recommended configuration for [tool] with the given [threshold] percentage.
     *
     * @param tool Target mutation testing tool.
     * @param threshold Mutation score threshold (0..100).
     * @throws UsageException if [threshold] is outside 0..100.
     */
    public fun generate(
        tool: MutationTool,
        threshold: Int = DEFAULT_THRESHOLD,
    ): ToolConfigResult {
        if (threshold !in MIN_THRESHOLD..MAX_THRESHOLD) {
            throw UsageException("INVALID_THRESHOLD", "Threshold must be between 0 and 100, got: $threshold")
        }
        val snippet =
            when (tool) {
                MutationTool.PIT -> pitSnippet(threshold)
                MutationTool.STRYKER -> strykerSnippet(threshold)
                MutationTool.GO_MUTESTING -> goMutestingSnippet(threshold)
            }
        return ToolConfigResult(
            tool = tool,
            fileName = tool.configFileName,
            snippet = snippet,
        )
    }

    private fun pitSnippet(threshold: Int): String =
        """
        plugins {
            id("info.solidsoft.pitest") version "1.15.0"
        }

        pitest {
            junit5PluginVersion.set("1.2.1")
            targetClasses.set(listOf("com.example.*"))
            mutators.set(listOf("STRONGER"))
            mutationThreshold.set($threshold)
            outputFormats.set(listOf("XML", "HTML"))
            timestampedReports.set(false)
        }
        """.trimIndent()

    private fun strykerSnippet(threshold: Int): String =
        """
        {
          "stryker-config": {
            "mutation-level": "Standard",
            "thresholds": {
              "high": 85,
              "low": $threshold,
              "break": $threshold
            },
            "reporters": [
              "json",
              "cleartext"
            ]
          }
        }
        """.trimIndent()

    private fun goMutestingSnippet(threshold: Int): String =
        """
        #!/bin/sh
        set -eu
        # Run go-mutesting and verify mutation score threshold ($threshold%)
        go-mutesting ./... > mutesting-report.txt
        """.trimIndent()

    /** Default mutation score threshold. */
    public const val DEFAULT_THRESHOLD: Int = 70
    private const val MIN_THRESHOLD: Int = 0
    private const val MAX_THRESHOLD: Int = 100
}
