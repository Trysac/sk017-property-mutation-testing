# Step-by-Step Flow: Mutation Triage

1. **Generate Tool Config**:
   Use `references/tool-configs.md` to configure `PIT`, `Stryker.NET`, or `go-mutesting`.
2. **Parse Report**:
   Run `sh scripts/survivors.sh <report> 70`.
3. **Kill `SK017-R06` Boundary Survivors First**:
   Inspect the mutated condition (`<`, `<=`, `>`, `>=`) and add a parameterized boundary test or property generator edge case.
4. **Kill `SK017-R07` Return Value Survivors**:
   Add assertions on the return value of the mutated function.
5. **Cover `SK017-R08` Uncovered Mutants**:
   Add missing branch tests or remove unreachable code.
6. **Audit `SK017-R10` Equivalent Candidates**:
   Document verified equivalent mutants in `templates/report.md`.
7. **Re-verify `SK017-R09` Score Threshold**:
   Re-run triage after the user updates the mutation report until exit code is `0`.
