# Snowball 3.0 progress

Read this first in any new session, then `PLAN.md`. Branch: `claude/v3-audit-5b5569` (a git
worktree under `.claude/worktrees/v3-audit-5b5569`, not pushed).

## Now: Phase 0 done, waiting for approval

- `PLAN.md` holds the audit, the proposed work for P1–P6, the risks and ten questions (§6).
- **Nothing in the product has changed.** Work on P1 starts only after the user approves the
  plan and answers the questions (or accepts the recommendations).
- Research written by subagents:
  - `docs/research/hotwire.md`
  - `docs/research/perf-mods.md`

### Baseline, verified 2026-12-06 on `4c03566` (2.1.0)

- `cd client; ./gradlew build`: 272 unit tests per version (26.2, 1.21.11), 0 failures, 1 skipped
  (`SkinLibraryTest`).
- `./gradlew -p legacy build`: passes.
- `cd launcher; npm test`: 24 files, 196 tests pass. `npm run typecheck`: passes.
- Game tests: not run in Phase 0 (nothing changed).

## Next

1. P0.5, the Sodium/Iris fix (`PLAN.md` §3), as its own commit. Then P1 Spotify. The first P1 step is the watcher's process factory and its
   tests, then the stdin command protocol.
