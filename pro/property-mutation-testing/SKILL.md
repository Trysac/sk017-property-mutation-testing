---
name: property-mutation-testing
description: "Guide property-based testing (jqwik, rapid, FsCheck) and mutation testing (PIT, Stryker.NET, go-mutesting): derive properties, configure tools and triage surviving mutants. Use to strengthen weak tests."
---

# Property & Mutation Testing Skill (Pro)

Full multi-ecosystem agent skill for JVM (`jqwik` + `PIT`), Go (`rapid` + `go-mutesting`), and .NET (`FsCheck` + `Stryker.NET`). Covers all ten rules (`SK017-R01` through `SK017-R10`).

## When to Activate

- Designing property-based tests in Kotlin, Java, Go, or C#.
- Auditing existing property suites for constant generators (`SK017-R04`) or tautological assertions (`SK017-R05`).
- Generating production-ready configuration for `PIT`, `Stryker.NET`, or `go-mutesting`.
- Triaging surviving conditional boundary (`SK017-R06`), return value (`SK017-R07`), uncovered (`SK017-R08`), below-threshold (`SK017-R09`), and candidate equivalent (`SK017-R10`) mutants.

## Complete Agent Flow

1. **Scan Sources for Missing Properties and Test Smells (`SK017-R01`..`R05`)**:
   - Run `sh scripts/scan-props.sh <src-dir>` or `pmt props <src-dir> --format md`.
   - Review `references/catalog-jvm-go-dotnet.md` for ecosystem-specific idioms.
2. **Author Property Tests**:
   - Write roundtrip (`R01`), idempotence (`R02`), and sorting/permutation (`R03`) properties.
   - Replace constant generators (`R04`) and trivial assertions (`R05`).
3. **Configure the Mutation Tool**:
   - Apply the template from `references/tool-configs.md` or run `pmt config --tool pit|stryker|go-mutesting`.
4. **Execute Mutation Tool (User Action)**:
   - Have the user run `PIT`, `Stryker.NET`, or `go-mutesting` locally or in CI and save the report.
5. **Triage Mutation Report (`SK017-R06`..`R10`)**:
   - Run `sh scripts/survivors.sh <report> [threshold]` or `pmt mutants --report <report> --threshold 70`.
   - Follow `flows/mutation-triage-flow.md` and `references/equivalent-mutants.md`.
6. **Deliver Final Report**:
   - Fill out `templates/report.md` documenting killed mutants, new properties, and verified equivalent mutants.
