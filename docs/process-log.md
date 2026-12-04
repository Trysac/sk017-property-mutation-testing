# Process log: sk017

Written from the factory ledger; the last gate rounds were repaired by hand.

## Time

- Generation and fix rounds in the factory: 4282 s of model time
- Hand fix: 150 min

## Tokens

- Calls: 10
- input_tokens: 2541376
- output_tokens: 163368
- Cost: USD 5.0121

| Phase | Calls | Input | Output | USD |
|---|---|---|---|---|
| fix-1 | 2 | 1027986 | 15835 | 0.9754 |
| fix-2 | 2 | 419215 | 21184 | 0.5527 |
| fix-3 | 2 | 904815 | 7570 | 0.9022 |
| fix-4 | 1 | 165578 | 4714 | 0.2055 |
| generation | 3 | 23782 | 114065 | 2.3764 |

## Errors, causes and fixes

- The factory ran out of its fix budget with the gates still failing.
- Hand fix cause: Kotlin lint gate failed: 27 detekt issues (ThrowsCount, TooManyFunctions, LongMethod, MagicNumber) plus ktlint line length; refactor exposed parser/analyzer logic bugs (R05 false positive, Stryker nested location regex)
- Hand fix: Split analyzers into parsers and checks objects, added usageError helper, fixed property-smell function tracking and Stryker mutant splitting

## Decisions

- See docs/decisions/.

## Verification

- The factory gate image ran scripts/check.sh to exit 0 after the hand fix.
