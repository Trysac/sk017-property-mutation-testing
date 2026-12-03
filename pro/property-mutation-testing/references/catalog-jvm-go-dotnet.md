# Complete Rule & Property Catalog (`SK017-R01` .. `SK017-R10`)

## SK017-R01: Encode/Decode Roundtrip

- **JVM (`jqwik`)**: `@Property fun roundtrip(@ForAll s: String) = assertEquals(s, Codec.decode(Codec.encode(s)))`
- **Go (`rapid`)**: `rapid.Check(t, func(t *rapid.T) { s := rapid.String().Draw(t, "s"); if Decode(Encode(s)) != s { t.Fatal("mismatch") } })`
- **.NET (`FsCheck`)**: `Prop.ForAll<string>(s => Codec.Decode(Codec.Encode(s)) == s).QuickCheckThrowOnFailure();`

## SK017-R02: Normalization Idempotence

- **Invariant**: `normalize(normalize(x)) == normalize(x)`
- Catches double-escaping, repeated prefix stripping, and case-folding drift.

## SK017-R03: Sorting Order & Permutation

- **Invariants**:
  1. Adjacent elements satisfy `out[i] <= out[i + 1]`.
  2. `out.size == input.size` and element frequency maps match.

## SK017-R04: Constant Generator Smell

- **Bad**: `Arbitraries.just(1)`, `rapid.Just(1)`, `Gen.Constant(1)`
- **Good**: `Arbitraries.integers().between(1, 10_000)`, `rapid.IntRange(1, 10000)`, `Gen.Choose(1, 10000)`

## SK017-R05: Trivial Property Assertion

- **Bad**: `assertTrue(true)`, `assertEquals(x, x)`
- **Good**: Assert postconditions, metamorphous relations, or reference oracle equivalence.

## SK017-R06 .. SK017-R10: Mutation Rules

| Rule | Trigger | Action |
| --- | --- | --- |
| `SK017-R06` | Surviving boundary mutant (`<` vs `<=`) | Add exact boundary test (`limit`, `limit - 1`, `limit + 1`) |
| `SK017-R07` | Surviving return value mutant | Assert method return value in caller test |
| `SK017-R08` | `NO_COVERAGE` / `NoCoverage` / `SKIP` | Add test covering branch or delete dead code |
| `SK017-R09` | Score `< threshold` | Kill `R06`..`R08` mutants until score >= threshold |
| `SK017-R10` | Equivalent candidate (`hashCode`, `toString`, capacity) | Verify equivalence manually and document |
