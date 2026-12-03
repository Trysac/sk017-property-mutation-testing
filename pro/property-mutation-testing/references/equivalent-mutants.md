# Equivalent Mutant Triage Strategy (`SK017-R10`)

## Golden Rule

Never discard a surviving mutant silently. Every `SK017-R10` finding must be classified into one of two outcomes:

1. **Killable Mutant**: The mutation changes observable output or state under a specific input. Write a test that kills it.
2. **True Equivalent Mutant**: No possible input can distinguish the mutated program from the original.

## Common True Equivalent Patterns

- **Performance Pre-allocation**: `ArrayList(16)` mutated to `ArrayList(0)`—observable contents are identical.
- **Cached Hash Seed**: Mutating an internal lazy check from `if (hash == 0)` when `0` recomputes deterministically.
- **Clamped Boundary**: `if (x >= 0) max(0, x)` where `x == 0` yields `0` in both branches.

## How to Document

Record the file, line, mutator, and mathematical proof of equivalence in `templates/report.md`, and add narrow method exclusions (`excludedMethods` in PIT or `ignore-methods` in Stryker.NET) where supported.
