# Architecture

## Overview

`property-mutation-testing` (`io.github.trysac.property_mutation_testing`) is organized into five pure, deterministic modules with zero external runtime dependencies:

1. `Models.kt`: Immutable domain models (`Finding`, `RuleId`, `MutantRecord`, `MutationAnalysisResult`, `ToolConfigResult`, `CliExecutionResult`) and typed enums.
2. `PropsAnalyzer.kt`: Static source and test analyzer implementing rules `SK017-R01` through `SK017-R05` across Kotlin, Java, Go, and C#.
3. `ConfigGenerator.kt`: Deterministic configuration template generator for `PIT`, `Stryker.NET`, and `go-mutesting`.
4. `MutantsAnalyzer.kt`: Offline parser for PIT XML, Stryker.NET JSON, and go-mutesting text reports implementing rules `SK017-R06` through `SK017-R10`.
5. `ReportFormatter.kt` & `PmtCli.kt`: Deterministic Markdown and JSON rendering and argument dispatcher returning structured exit codes (`0`, `1`, `2`).

## Safety and Determinism Boundaries

- Input files are capped (`MAX_FILE_BYTES = 1 MiB` for sources, `MAX_REPORT_BYTES = 2 MiB` for mutation reports, `MAX_DIRECTORY_DEPTH = 16`, `MAX_FILES_ANALYZED = 500`).
- No external processes, mutation tools, network requests, or environment variable reads are ever performed.
- Findings implement `Comparable<Finding>` sorted by `(ruleId, file, line, symbol, message)` to guarantee byte-identical output across runs.
