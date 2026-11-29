# Plan: Notes, tags and call outcomes

Approved planned successor; implementation has not started.

- [~] Specify annotation linkage, retention and editing semantics. The repository audit records conservative historical references and independent authored identity; establish the provider UUID contract before promising durable automatic linkage.
- [x] Choose storage ownership and reuse. Use a separate Room schema-1 annotation database, preserve installed ledger/import schemas unchanged, and require preserving future annotation migrations. Reuse existing queries before considering a search dependency; see the specification's audit decisions.
- [ ] Implement notes, tags and outcomes with tests for edits, source disappearance/reuse and lifecycle recovery.
- [ ] Extend journal search and explicit exports without overwriting user-owned calendar content.
- [ ] Qualify migrations, permission loss, accessibility and deletion boundaries; record source-bound evidence.

## Evidence

Use the [shared checkpoint](../../product-roadmap-android17.md#implementation-checkpoint) for accepted commands/results, source revision and outstanding checks. Do not duplicate raw logs or count authored code as passing qualification.
