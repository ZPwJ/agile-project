# AGENTS.md

Rules for humans and AI agents (Claude Code, Codex, others). Mandatory. Non-compliance = PR rejected.

## Stack

- Java 21, Spring Boot 3, Maven (always `./mvnw`, never global `mvn` in scripts), PostgreSQL, H2 in tests, Lombok, JUnit 5, Mockito.
- Setup: `make setup`. Full verification: `make verify`.

## Base branch

- `feature/I1S-7.7-g2` = our **main**. All PRs target it.
- No direct commits or pushes to `feature/I1S-7.7-g2` or `main` (blocked by hooks + branch protection).
- Merge only via PR.

## Tasks — GitHub Project

- Board: https://github.com/orgs/ZPwJ/projects/13
- Task = issue in `ZPwJ/agile-project` added to project 13. **Task ID = issue number.**
- Task on the board first, code second. No task, no branch.
- Requirements: `docs/requirements.md` (IDs `WF-*`, `WNF-*`, `GH-*`, `ODD-*`, `DOC-*`). Every task carries the requirement IDs it covers (label or title). A PR that changes a requirement's state updates the coverage matrix in that file. Requirement without a task = gap → new task.
- Fields:
  - `Status`: `Todo` → `In Progress` (work started) → `Done` (after merge).
  - `Assignees`: person responsible (also when AI does the work).
  - `Executor`: `Human` | `AI`.
- AI picks up a task only when: `Executor = AI`, `Status = Todo`, and it has an assignee. Details: skill `project-task`.

## People

Allowed names: `piotr` | `czarek` | `bartek` | `kacper` | `michal`. Others = rejected by hooks and CI.

## 1 branch = 1 feature

- One branch = one task = one PR. Don't mix changes.
- Format: `<type>/<name>/<task-id>/<short-description>`
  - type: `feat` | `fix` | `refactor` | `test` | `docs` | `chore` | `ci` | `perf` | `build`
  - description: kebab-case, `[a-z0-9-]`
  - example: `feat/piotr/12/sprint-velocity-endpoint`
- Always branch from a fresh `origin/feature/I1S-7.7-g2`.

## Commits

- Free-form message. History stays clean anyway: PRs are squash-merged with the PR title.
- **No AI attribution**: no `Co-Authored-By: Claude/Codex/...`, `Generated with ...`, 🤖. A commit looks like the author's commit. Hook rejects it.

## Pull Request

- Target: `feature/I1S-7.7-g2`.
- Title: `[<name>] <type>(#<id>): <description>` — e.g. `[piotr] feat(#12): add sprint velocity endpoint`
- Name and ID in the title = name and ID from the branch (checked by CI).
- Body: PR template + `Closes #<id>` (links the PR to the task in the project).
- No AI attribution in title or body.
- Review: **@pr3civk** (CODEOWNERS). Merge only after approval + green CI. Merge: squash.

## Quality gates (husky)

| Hook | Checks |
|---|---|
| `pre-commit` | branch name, no commits on base/main, secret scan of the staged diff |
| `commit-msg` | no AI attribution |
| `pre-push` | branch name, push to base/main blocked, no AI attribution in new commits, `./mvnw -B verify` (build + all tests = regression) |

- Pushing an untested branch also requires a green build and tests.
- **No `--no-verify`.** CI repeats the same checks — bypassing hooks surfaces on the PR anyway.

## Code rules

Details and examples: skill `java-clean-code`.

- **KISS**: the simplest solution that works. No speculative or "just in case" abstractions.
- **YAGNI / DRY**: only what the task requires; no copy-pasted logic.
- **SOLID**:
  - S — a class/method has one reason to change.
  - O — extend via new implementations, not type-based `if`s.
  - L — implementations fully substitutable through the interface.
  - I — small, purposeful interfaces.
  - D — depend on abstractions, constructor injection (`@RequiredArgsConstructor` + `private final`). No field `@Autowired`.
- **Functional style** (preferred despite Java):
  - immutability: `record`, `final` fields, `List.of`/`Stream.toList()`, no setters in new domain code except JPA entities,
  - Stream API instead of accumulator loops, when readable,
  - pure functions without side effects in business logic; effects (DB, IO) at the edges (service/repository),
  - `Optional` as a return value, never as a field/parameter; never return `null`,
  - `sealed` interfaces + pattern matching `switch` instead of `if/instanceof` chains,
  - small functions, composition over inheritance.
- **No comments in code.** Code must read through its names. A comment = a signal to refactor (exception: public API Javadoc, if the task requires it).
- Naming: classes `PascalCase` nouns, methods `camelCase` verbs, constants `UPPER_SNAKE_CASE`, booleans `is/has/can`. No abbreviations and no `Util`/`Manager`/`Helper` in new classes.
- Layers: `controller` → `service` → `repository`; DTOs at the API boundary, mapper for conversion; entities don't leave the service.
- Exceptions: dedicated, with messages from `ExceptionMessages`; handled in a single `@ControllerAdvice`.
- Surgical changes: don't refactor code unrelated to the task; spotted problem → separate task.

## Tests — BDD

- Every feature and bugfix has tests. Bugfix = first a test reproducing the bug.
- Name: `should<Expectation>When<Condition>` + `@DisplayName("given ..., when ..., then ...")`.
- Test body in three blocks given / when / then separated by a blank line (no comments).
- One scenario = one test. Test builders from `src/test/.../builder`.
- Regression: `./mvnw verify` runs the **entire** test suite. No existing test may be removed or disabled (`@Disabled`) without reviewer approval.
- Existing old-style tests stay; new ones are written in BDD.

## Security

- Zero secrets in the repo (passwords, tokens, keys). Configuration via environment variables / profiles.
- Input validation at the API boundary (`@Valid`, Bean Validation).
- Authorization on every endpoint (Spring Security, Keycloak roles); deny by default.
- Parameterized queries only (JPA/`@Query` with parameters), no SQL/JPQL string concatenation.
- Don't log sensitive data (tokens, passwords, personal data).
- API errors without stack traces or implementation details.
- New dependencies only with justification in the PR; no versions with known CVEs.
- CSV export: neutralize formula injection (`=`, `+`, `-`, `@` at the start of a cell).

## Prompt history

- Every AI prompt is logged in `prompt-history/<gh-login>/<YYYY-MM-DD>.md`.
- Claude Code: automatically (`UserPromptSubmit` hook in `.claude/settings.json`).
- Other agents (Codex etc.): at the start of every response the agent appends the user's prompt itself:
  `printf '%s' "<prompt>" | node scripts/log-prompt.mjs codex`
- Files are committed together with the task. Don't paste secrets into prompts — pre-commit strips them from the commit, but they stay locally.

## Skills

Directory: `.agents/skills/` (Claude sees them via `.claude/skills`).

| Skill | When |
|---|---|
| `project-task` | task start/end: board, branch, commit, PR |
| `java-clean-code` | writing and refactoring Java code |
| `code-review` | PR/diff review: cleanliness, SOLID, KISS, tests, security |

## Pre-PR checklist

- [ ] task on the board, `Status = In Progress`
- [ ] requirement IDs listed in PR, coverage matrix in `docs/requirements.md` updated
- [ ] branch name and PR title match the format
- [ ] `make verify` green
- [ ] BDD tests for new logic
- [ ] no comments, secrets, AI attribution
- [ ] self-review with the `code-review` skill
