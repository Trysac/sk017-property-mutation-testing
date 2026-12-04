# CLI Usage (`pmt`)

`property-mutation-testing` (`pmt`) is a deterministic offline CLI and library that analyzes source files for missing property-based tests and triages mutation testing reports without executing untrusted code or tools.

## Subcommands

### 1. `pmt props`

Scans source and test files to identify candidate functions for property-based testing (`SK017-R01`..`R03`) and property test smells (`SK017-R04`..`R05`).

```text
pmt props <src> [--lang kotlin|java|go|csharp] [--format json|md]
```

Flags:
- `<src>`: Path to a source file or directory (required).
- `--lang kotlin|java|go|csharp`: Filter analysis to a specific language ecosystem.
- `--format json|md`: Output format (defaults to `md`).

### 2. `pmt config`

Generates a deterministic mutation testing configuration snippet for the chosen ecosystem.

```text
pmt config --tool pit|stryker|go-mutesting [--threshold 70] [--format json|md]
```

Flags:
- `--tool pit|stryker|go-mutesting`: Target mutation tool (required).
- `--threshold <0..100>`: Minimum mutation score percentage (defaults to `70`).
- `--format json|md`: Output format (defaults to `md`).

### 3. `pmt mutants`

Parses an existing mutation report (`PIT` XML, `Stryker.NET` JSON, or `go-mutesting` text output), groups surviving and uncovered mutants, flags equivalent mutant candidates, and checks the mutation score against `--threshold`.

```text
pmt mutants --report <file> [--threshold 70] [--format json|md]
```

Flags:
- `--report <file>`: Path to the mutation report file (required).
- `--threshold <0..100>`: Minimum passing mutation score percentage (defaults to `70`).
- `--format json|md`: Output format (defaults to `md`).

## Exit Codes

- `0`: Execution succeeded with zero findings.
- `1`: Execution succeeded and emitted one or more findings (including `SK017-R09` when the mutation score is below `--threshold`).
- `2`: Usage error, invalid argument, missing path, file size limit exceeded, or corrupt report.
