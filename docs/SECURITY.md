# Security Policy & Threat Model

## Threat Model

`property-mutation-testing` processes untrusted source files and mutation testing reports (XML, JSON, text). Key threats and mitigations:

1. **Arbitrary Code Execution**: The CLI never compiles or executes analysed source code and never invokes PIT, Stryker.NET, or go-mutesting.
2. **Denial of Service via Large Inputs**: `PropsAnalyzer` enforces a 1 MiB file cap, depth limit of 16, and 500-file maximum; `MutantsAnalyzer` enforces a 2 MiB report size cap.
3. **XML External Entity (XXE) Attacks**: PIT XML reports are parsed with bounded regular expressions over element tags rather than an external entity-resolving XML parser, preventing XXE and SSRF completely.
4. **Data Exfiltration**: Neither the Kotlin CLI nor the POSIX shell/awk scripts perform network access or read environment variables.
