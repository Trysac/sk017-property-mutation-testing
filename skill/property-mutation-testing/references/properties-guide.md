# Property-Based & Mutation Testing Checklist (Lite)

## Core Property Patterns (`SK017-R01`..`R03`)

| Rule | Pattern | Invariant Formula | Target Functions |
| --- | --- | --- | --- |
| `SK017-R01` | Roundtrip (Invertibility) | `decode(encode(x)) == x` | Codecs, serializers, parsers, formatters |
| `SK017-R02` | Idempotence | `f(f(x)) == f(x)` | `normalize`, `canonicalize`, `sanitize`, `trim`, `deduplicate` |
| `SK017-R03` | Invariant + Permutation | `isOrdered(sort(xs)) && count(sort(xs)) == count(xs)` | Sorting, ranking, partitioning |

## Property Smells to Avoid (`SK017-R04`..`R05`)

- **`SK017-R04` Constant Generator**: Never use `Arbitraries.just(1)`, `rapid.Just(1)`, or `Gen.Constant(1)` as the sole input generator for a property test. Constrain ranges instead (`Arbitraries.integers().between(1, 10_000)`).
- **`SK017-R05` Trivial Property**: Never leave `assertTrue(true)` or `assertEquals(x, x)` inside a `@Property` method.

## PIT Surviving Mutant Triage (`SK017-R06`..`R10`)

1. **`SK017-R06` (`ConditionalsBoundaryMutator`)**: Off-by-one boundary (`<` vs `<=`). Add tests at `limit - 1`, `limit`, and `limit + 1`.
2. **`SK017-R07` (`ReturnValsMutator` / `*ReturnsMutator`)**: Return value ignored or unasserted. Assert the exact return value.
3. **`SK017-R08` (`NO_COVERAGE`)**: Code never executed by tests. Add a test or remove dead code.
4. **`SK017-R09` (Mutation Score < Threshold)**: Overall score is too low; kill `R06` and `R07` survivors first.
5. **`SK017-R10` (Candidate Equivalent Mutant)**: Mutations in `hashCode`, `toString`, logging, or pre-allocation capacity hints must be reviewed and documented, never silently ignored.
