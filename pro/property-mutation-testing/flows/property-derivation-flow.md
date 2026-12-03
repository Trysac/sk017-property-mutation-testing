# Step-by-Step Flow: Deriving Property-Based Tests

1. **Run Static Discovery**:
   Execute `sh scripts/scan-props.sh <src>` to list `SK017-R01`..`R05` findings.
2. **Classify Domain Functions**:
   - Symmetric pairs (`encode`/`decode`, ` compress`/`decompress`) -> Roundtrip property (`R01`).
   - Projectors (`normalize`, `sanitize`, `clean`) -> Idempotence property (`R02`).
   - Collection transformers (`sort`, `dedup`) -> Metamorphic and invariant properties (`R03`).
3. **Design Bounded Generators**:
   - Constrain inputs to valid domain subsets using `@IntRange`, `Arbitraries.strings().alpha()`, `rapid.SliceOf`, or `Arb.From`.
   - Verify that no generator returns a constant (`R04`).
4. **Verify Assertions**:
   - Ensure every property asserts a non-tautological relationship (`R05`).
