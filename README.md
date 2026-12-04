# property-mutation-testing

Deterministic CLI and agent skill to guide property-based testing (`jqwik`, `rapid`, `FsCheck`) and mutation testing (`PIT`, `Stryker.NET`, `go-mutesting`): derive candidate properties, generate tool configurations, and triage surviving mutants.

## Install

Require JDK 21+. Build and check the library and CLI with the Gradle wrapper:

```bash
./gradlew check
```

To use the zero-build Lite skill directly, copy `skill/property-mutation-testing/` into your agent skills directory.

## Usage

Scan source files for missing property tests (`SK017-R01`..`R05`), generate mutation tool configuration, or triage a mutation report (`SK017-R06`..`R10`):

```kotlin
import io.github.trysac.property_mutation_testing.PmtCli

val res = PmtCli.execute(
    listOf("mutants", "--report", "pit_surviving.xml", "--threshold", "70", "--format", "md"),
)
println("exit=${res.exitCode}\n${res.output}")
```

Example output:

```text
exit=1
# Mutation Triage Report

- **Tool**: `pit`
- **Score**: 54% (threshold: 70%)
- **Mutants**: 11 total, 6 killed, 4 survived, 1 uncovered

| Rule | Severity | Location | Symbol | Message |
| --- | --- | --- | --- | --- |
| SK017-R06 | warning | DiscountCalculator.kt:14 | `isEligible` | Surviving conditional boundary mutant 'ConditionalsBoundaryMutator' in 'isEligible'. |
| SK017-R07 | warning | DiscountCalculator.kt:22 | `computeRate` | Surviving return value mutant 'PrimitiveReturnsMutator' in 'computeRate'. |
| SK017-R08 | warning | DiscountCalculator.kt:35 | `legacyFallback` | Mutant 'MathMutator' in 'legacyFallback' has no test coverage. |
| SK017-R09 | error | pit_surviving.xml:1 | `mutationScore` | Mutation score 54% (6/11) is below threshold 70%. |
| SK017-R10 | warning | DiscountCalculator.kt:48 | `hashCode` | Candidate equivalent mutant 'MathMutator' in 'hashCode' (equivalent hashCode cache seed mutation): review and document, never discard silently. |
```

## Exit codes

| Code | Meaning |
| --- | --- |
| `0` | No findings; all checks and mutation score thresholds passed |
| `1` | Findings detected (missing properties, property test smells, surviving mutants, or score below `--threshold`) |
| `2` | Usage error (unknown flag, missing file, or corrupt mutation report) |
