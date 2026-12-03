# Property & Mutation Testing Audit Report

## 1. Executive Summary

- **Target module**: `<module-or-package>`
- **Ecosystem**: `<JVM (jqwik + PIT) | Go (rapid + go-mutesting) | .NET (FsCheck + Stryker.NET)>`
- **Mutation score**: `<before>% -> <after>%` (Threshold: `<threshold>%`)

## 2. Derived Property Tests (`SK017-R01` .. `SK017-R05`)

| Rule | Function / Test | Property Invariant Added | Status |
| --- | --- | --- | --- |
| `SK017-R01` | `encode` / `decode` | `decode(encode(x)) == x` | Completed |
| `SK017-R02` | `normalize` | `normalize(normalize(x)) == normalize(x)` | Completed |
| `SK017-R03` | `sort` | Ordered + permutation preservation | Completed |

## 3. Surviving Mutant Triage (`SK017-R06` .. `SK017-R09`)

| Rule | Location | Mutator | Resolution |
| --- | --- | --- | --- |
| `SK017-R06` | `<file:line>` | `ConditionalsBoundaryMutator` | Killed via boundary property test |
| `SK017-R07` | `<file:line>` | `PrimitiveReturnsMutator` | Killed by asserting return value |
| `SK017-R08` | `<file:line>` | `NO_COVERAGE` | Covered by new test case |

## 4. Candidate Equivalent Mutants (`SK017-R10`)

| Location | Mutator | Equivalence Justification |
| --- | --- | --- |
| `<file:line>` | `<mutator>` | `<why no input can observe a difference>` |
