# Rule Reference (`SK017-R01` .. `SK017-R10`)

## SK017-R01 — Encode/decode pair without roundtrip property test

- **What**: Detects `encode*`/`serialize*`/`marshal*` functions paired with `decode*`/`deserialize*`/`unmarshal*` that lack a roundtrip property test (`decode(encode(x)) == x`).
- **Why**: Example-based unit tests miss multi-byte characters, empty payloads, and escaping boundaries.
- **Fix**: Add a `@Property` (`jqwik`), `rapid.Check`, or `Prop.ForAll` (`FsCheck`) test asserting `decode(encode(x)) == x` across arbitrary inputs.
- **Heuristic caveat**: Matches by function naming conventions and call patterns in tests; custom inverse function names may require manual pairing.

## SK017-R02 — Normalization function without idempotence property test

- **What**: Detects `normalize*`/`canonicalize*`/`sanitize*` functions without an idempotence property test (`f(f(x)) == f(x)`).
- **Why**: A normalizer that changes already normalized values causes subtle bugs when invoked twice across pipeline stages.
- **Fix**: Write a property test asserting `normalize(normalize(x)) == normalize(x)` for arbitrary strings or domain values.
- **Heuristic caveat**: Relies on function identifiers starting with normalization prefixes.

## SK017-R03 — Sorting function without ordering and permutation property test

- **What**: Detects `sort*`/`orderBy*` functions that are not verified for both element ordering (`a <= b`) and length/permutation preservation.
- **Why**: Checking only that output is sorted allows a buggy implementation to drop or duplicate elements.
- **Fix**: Assert both pairwise ordering (`zipWithNext`) and collection size/element counts in a property test.
- **Heuristic caveat**: Static inspection checks for ordering and size assertions referencing the sort function.

## SK017-R04 — Property test with constant generator

- **What**: Detects property generators returning a single constant value (`Arbitraries.just(...)`, `Gen.Constant(...)`, `rapid.Just(...)`).
- **Why**: A constant generator reduces a property test to a single hardcoded example while giving a false impression of input space exploration.
- **Fix**: Replace constant generators with bounded domain generators (`Arbitraries.integers().between(...)`, `rapid.IntRange(...)`).
- **Heuristic caveat**: Intentional constant components inside composite generators (`Combinators.combine`) should be extracted to example tests if the entire generator is constant.

## SK017-R05 — Trivial property test assertion

- **What**: Detects property tests containing tautological assertions (`assertTrue(true)`, `assertEquals(x, x)`) or no assertion at all.
- **Why**: A property test that never asserts a meaningful invariant always passes and kills zero mutants.
- **Fix**: Assert a concrete domain invariant (roundtrip, idempotence, metamorphous relation, or postcondition).
- **Heuristic caveat**: Custom assertion helpers not starting with standard `assert*`/`Should` prefixes may need explicit assertions in the test body.

## SK017-R06 — Surviving mutant in conditional boundary

- **What**: Flags surviving mutants produced by conditional boundary mutators (`ConditionalsBoundaryMutator`, `<` to `<=`, `>=` to `>`).
- **Why**: Surviving boundary mutants mean off-by-one bugs at exact threshold values are not detected by the test suite.
- **Fix**: Add boundary test cases or constrained property generators targeting the exact threshold `N`, `N - 1`, and `N + 1`.
- **Heuristic caveat**: Rarely, a boundary change is compensated by downstream clamping (`Math.min`/`Math.max`); verify before marking equivalent.

## SK017-R07 — Surviving mutant in return value

- **What**: Flags surviving mutants where a method's return value was replaced (`PrimitiveReturnsMutator`, `BooleanTrueReturnValsMutator`, `NullReturnValsMutator`, `ReturnValue`).
- **Why**: If mutating a return value does not break any test, callers or tests ignore the returned result.
- **Fix**: Assert the returned value directly in unit or property tests.
- **Heuristic caveat**: Builder methods returning `this` only for fluent chaining may survive if callers do not chain in tests.

## SK017-R08 — Mutant without test coverage

- **What**: Flags mutants with status `NO_COVERAGE` / `NoCoverage` / `SKIP`.
- **Why**: Uncovered mutants reduce the mutation score and reveal dead or untested execution paths.
- **Fix**: Either add tests exercising the branch or remove dead defensive code.
- **Heuristic caveat**: Generated boilerplate or logging guards can be excluded in the mutation tool configuration (`excludedMethods`).

## SK017-R09 — Mutation score below threshold

- **What**: Emits an `error` finding when the integer mutation score `(killed * 100) / total` is strictly below `--threshold` (default `70`).
- **Why**: Enforces a repeatable quality gate in CI so test effectiveness does not regress over time.
- **Fix**: Kill high-priority surviving mutants (`R06`, `R07`) and cover `R08` paths until the score meets the agreed threshold.
- **Heuristic caveat**: Equivalent mutants inflate the denominator until excluded or documented.

## SK017-R10 — Candidate equivalent mutant requires review

- **What**: Marks surviving mutants in `hashCode`, `toString`, logging calls, or capacity hints as candidate equivalent mutants.
- **Why**: Equivalent mutants have identical observable behavior to the original code and cannot be killed by any test, but silently discarding them hides real gaps.
- **Fix**: Inspect the source line, confirm behavioral equivalence, and document or exclude the method in tool configuration.
- **Heuristic caveat**: Heuristic matching on method/description names is advisory; human verification is mandatory.
