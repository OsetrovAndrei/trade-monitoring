---
name: prepare-pr
description: Finish a task: self-review, run targeted checks, commit with the project's author rules and open a small English PR from the template.
---
1. `git diff origin/main...HEAD --stat`: if more than one concern or over ~500 changed lines, split it.
2. Run the `reviewer` agent on the diff and fix blocking findings. Run only affected modules' tests plus `:tools:architecture-tests:test`.
3. Commit: author `Andrew Osetrov <AndruxaOsetrov@gmail.com>` (local git config), message in English, Claude as `Co-Authored-By` trailer.
4. Push the branch assigned to the session; open the PR with title and body in English following `.github/pull_request_template.md`.
5. Save any non-obvious fact learned (quirks, decisions) to project memory, then end the thread; the next task gets a new thread.
