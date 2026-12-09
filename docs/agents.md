# Agent scheme for TradeMonitoring

Goal: ship the MVP fast with minimal usage-limit burn. Three ideas: cheap models for routine work, short threads that read `CLAUDE.md` instead of re-exploring, and parallel work only on modules that do not overlap.

## Roles and models

| Role | File | Model | Tools | Use for |
| --- | --- | --- | --- | --- |
| Orchestrator | project coordinator chat (not a file) | Opus | all | Split the roadmap into independent threads, track PRs, merge order |
| `architect` | `.claude/agents/architect.md` | Opus | read-only | Module boundaries, contracts, plan before a big task |
| `explorer` | `.claude/agents/explorer.md` | Haiku | read-only | "Where is X", dependency lookups, summaries |
| `server-dev` | `.claude/agents/server-dev.md` | Sonnet | edit + bash | Ktor services, exchange adapters, workers, DB |
| `android-dev` | `.claude/agents/android-dev.md` | Sonnet | edit + bash | Compose screens, ViewModels, feature modules, Aurora UI |
| `test-writer` | `.claude/agents/test-writer.md` | Sonnet | edit + bash | Unit, contract and Konsist tests |
| `reviewer` | `.claude/agents/reviewer.md` | Opus | read-only + bash | Review before opening a PR: bugs, boundaries, RU toggle, i18n |
| `fixer` | `.claude/agents/fixer.md` | Haiku | edit + bash | CI failures, lint, version bumps, string translations RU/EN/UK |

Rule of thumb: Opus decides and checks, Sonnet builds, Haiku looks things up and does chores. Default model for new implementation threads: Sonnet. Use Opus only for design, tricky debugging and the final review.

## Flow of a task (MAS pattern)
1. Orchestrator picks the next stream from `docs/roadmap.md` whose dependencies are merged and whose modules no open stream owns.
2. Big or unclear item: `architect` writes a short plan (files, modules, contract changes, tests).
3. Implementer (`server-dev` or `android-dev`) builds from the plan using the matching skill from `.claude/skills`; `explorer` is used instead of reading the repo wholesale.
4. `test-writer` covers it (or the implementer does for small tasks).
5. `reviewer` runs on the diff; blockers are fixed; then the PR is opened with `prepare-pr`.
6. CI red: `fixer` handles it, re-running only the failing job.
7. Simple PR (tests, docs, translations, dependency bumps) with green CI and a clean review: the thread merges it. Anything else: Andrew merges.

## Skills (recipes in `.claude/skills`)
`add-exchange-adapter`, `add-service-endpoint`, `add-feature-module`, `add-compose-screen`, `prepare-pr`.

## Parallel work
Streams, the modules each one owns, dependencies, gates and the limit of 3 streams at once are in `docs/roadmap.md`. Threads run in parallel only when the modules they own do not overlap. `settings.gradle.kts`, `gradle/libs.versions.toml`, `api-contract` and `app` are conflict hot spots: wave 0 sets them up for the whole MVP (features never edit `app`), and after that a change there is rare and is its own small PR, merged before the work that depends on it.

## Hygiene
- One concern per PR; CI must be green; a thread ends when its stream's last PR is merged.
- Non-obvious facts go to project memory, not into chat history.
- Do not run the full build repeatedly: target the module.
- Recommended: set Sonnet as the default model for new threads and switch to Opus on demand.
