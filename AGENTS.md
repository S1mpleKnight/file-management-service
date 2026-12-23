# AGENTS.md

Short map for every chat. Open the linked file when the task needs it. Do not copy those files into this one.

## Map

- Stack you are about to change: [docs/best-practices/README.md](docs/best-practices/README.md). Open that one practice file, not the whole folder.

## Do not miss

- A change is done when the matching best-practice file has been applied and every Java class stays at or under 500 lines.
- Commits use `new`, `fix`, or `feature`, then `: `, then a short message.

## Adding a rule

- Unsafe on every task: one or two lines in this file.
- Only for some paths: a `.cursor/rules/*.mdc` with `alwaysApply: false` and globs.
- Only for a named workflow: `alwaysApply: false`, a when-to-use `description`, and no globs.
