# Hand fix

The factory exhausted its fix budget with the gates still failing; the code was repaired by hand on 2026-12-03.

- Cause: Kotlin lint gate failed: 27 detekt issues (ThrowsCount, TooManyFunctions, LongMethod, MagicNumber) plus ktlint line length; refactor exposed parser/analyzer logic bugs (R05 false positive, Stryker nested location regex)
- Fix: Split analyzers into parsers and checks objects, added usageError helper, fixed property-smell function tracking and Stryker mutant splitting
- Effort: about 150 minutes.
