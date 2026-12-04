# Pure Offline Static and Mutation Report Analysis without External Tool Execution

Status: accepted (generated, pending human review)

## Context

Developers working in JVM, Go, and .NET need deterministic guidance to design property-based tests (jqwik, rapid, FsCheck), configure mutation testing tools (PIT, Stryker.NET, go-mutesting), and triage surviving mutants without executing untrusted source code or spawning mutation tools from the CLI.

## Decision

Implement a zero-dependency Kotlin CLI and library (`PmtCli`, `PropsAnalyzer`, `ConfigGenerator`, `MutantsAnalyzer`, `ReportFormatter`) paired with POSIX sh/awk scripts for the Lite and Pro skills. Enforce strict input size limits, parse PIT XML, Stryker.NET JSON, and go-mutesting text reports deterministically, and sort all findings by `(ruleId, file, line, symbol, message)`.

## Consequences

Output is byte-identical across runs, immune to XXE or command injection, requires no network or environment variable access, and works both as a compiled JVM library/CLI and as a zero-build agent skill.
