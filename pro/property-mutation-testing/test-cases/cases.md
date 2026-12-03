# Verification Test Cases & Expected Findings

## Case 1: `encode`/`decode` without roundtrip (`SK017-R01`)

- **Input**: `Codec.kt` declaring `fun encode(s: String)` and `fun decode(s: String)` without `@Property` roundtrip test.
- **Expected**: `Codec.kt:4: SK017-R01`, exit code `1`.

## Case 2: `normalize()` without idempotence (`SK017-R02`)

- **Input**: `Normalizer.kt` declaring `fun normalize(raw: String)` without `@Property` test.
- **Expected**: `Normalizer.kt:4: SK017-R02`, exit code `1`.

## Case 3: Constant generator returning `1` (`SK017-R04`)

- **Input**: `ConstantGeneratorTest.kt` containing `Arbitraries.just(1)`.
- **Expected**: `ConstantGeneratorTest.kt:12: SK017-R04`, exit code `1`.

## Case 4: PIT report with surviving `ConditionalsBoundary` (`SK017-R06`)

- **Input**: `pit_surviving.xml` with `ConditionalsBoundaryMutator` and `status="SURVIVED"`.
- **Expected**: `DiscountCalculator.kt:14: SK017-R06`, exit code `1`.

## Case 5: Report with 54% score and threshold 70 (`SK017-R09`)

- **Input**: `pit_surviving.xml` (`--threshold 70`).
- **Expected**: `pit_surviving.xml:1: SK017-R09`, exit code `1`.

## Case 6: Valid Stryker.NET JSON report

- **Input**: `stryker_valid.json` with 3 killed mutants (`--threshold 70`).
- **Expected**: Score `100%`, zero findings, exit code `0`.

## Case 7: Corrupt mutation report

- **Input**: `corrupt_report.txt`.
- **Expected**: Error message and exit code `2`.
