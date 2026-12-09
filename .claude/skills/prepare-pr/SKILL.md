---
name: prepare-pr
description: Finish a task: self-review, run targeted checks, commit with the project's author rules and open a small English PR from the template.
---
1. `git diff origin/main...HEAD --stat`: if more than one concern or over ~500 changed lines, split it.
2. Run the `reviewer` agent on the diff and fix blocking findings. Run only affected modules' tests plus `:tools:architecture-tests:test`.
3. Commit: author `Andrew Osetrov <AndruxaOsetrov@gmail.com>` (local git config), message in English, Claude as `Co-Authored-By` trailer.
4. Push the branch assigned to the session; open the PR with title and body in English following `.github/pull_request_template.md`.
5. Wait for CI. A simple PR (tests, docs, translations, dependency bumps) with green CI and a clean review is merged by the thread itself (`CLAUDE.md`, Workflow); anything else goes to Andrew. Save any non-obvious fact learned (quirks, decisions) to project memory. The thread ends when its stream's last PR is merged; the next stream gets a new thread.
