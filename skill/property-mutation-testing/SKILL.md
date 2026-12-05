---
name: property-mutation-testing
description: "Guide property-based testing (jqwik, rapid, FsCheck) and mutation testing (PIT, Stryker.NET, go-mutesting): derive properties, configure tools and triage surviving mutants. Use to strengthen weak tests."
metadata:
  version: "1.0.0"
---

# Property & Mutation Testing Skill (Lite)

Use this skill when example-based unit tests miss edge cases or high line coverage fails to detect behavioral bugs in JVM (Kotlin/Java), Go, or .NET codebases.

## When to Activate

- "Add property-based tests" or "derive jqwik / rapid / FsCheck properties".
- "Do my tests actually catch bugs?" or "set up mutation testing".
- "PIT mutants are surviving" or "triage surviving mutants".
- "Configure Stryker.NET or go-mutesting".

## When NOT to use

- Code with no tests at all: start with characterization-tests or go-test-craft, then strengthen with properties and mutants.
- Spotting obviously empty or tautological tests: ai-test-reviewer finds those faster without running any tool.
- Flaky failures caused by timing or shared state: use flaky-test-triage.
- Very slow suites where a full mutation run is unaffordable: scope it to the changed modules first, or skip mutation testing for that change.
- Frameworks outside jqwik, rapid, FsCheck, PIT, Stryker.NET and go-mutesting: the guidance and the survivor script target those tools.

## Agent Workflow

1. **Identify Candidate Properties (`SK017-R01`..`R05`)**:
   - Look for `encode`/`decode` pairs (`R01` roundtrip), `normalize`/`sanitize` functions (`R02` idempotence), and `sort` routines (`R03` ordering + permutation).
   - Audit existing `@Property` tests for constant generators (`R04`) and trivial assertions (`R05`).
   - Consult `references/properties-guide.md` for the property catalog.
2. **Write Property Tests**:
   - Implement properties using the project's framework (`jqwik` on JVM, `rapid` in Go, `FsCheck` on .NET).
3. **Configure Mutation Testing**:
   - Ask the user to run their mutation tool (`PIT`, `Stryker.NET`, or `go-mutesting`) and save the report.
4. **Triage Surviving Mutants (`SK017-R06`..`R10`)**:
   - Run `sh scripts/survivors.sh <mutations.xml> [threshold]` on PIT XML reports (no CLI build required) or `pmt mutants --report <file>`.
   - Prioritize conditional boundary survivors (`R06`), return value survivors (`R07`), and uncovered mutants (`R08`).
   - Flag candidate equivalent mutants (`R10`) for explicit review—never discard them silently.
5. **Iterate Until Threshold (`R09`) Passes**:
   - Add targeted unit or property tests until the mutation score meets the agreed threshold (default 70%).

## Running the Bundled Script (Zero Build Required)

```sh
sh skill/property-mutation-testing/scripts/survivors.sh path/to/mutations.xml 70
```

Exit codes:
- `0`: No surviving findings and score meets threshold.
- `1`: Surviving/uncovered mutants found or score is below threshold.
- `2`: Usage error or corrupt XML report.
