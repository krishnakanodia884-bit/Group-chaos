# Antigravity Engineering Workflow (`read2.md`)

## Priority

If this file conflicts with PROJECT.md or README.md, those files win.
Their approval stops override "do not stop after planning".
"Phase 1-7" here means workflow steps, not the product phases in PROJECT.md.

## Plugins and skills

Use the ones named in README.md when they are relevant.
If one isn't installed, tell me. Don't claim to have used it.

> Reusable instruction playbook. Ask Antigravity to "follow `read2.md`" to run any project or feature from concept to a working, tested build.
>
> _(Tip: Antigravity only auto-loads `GEMINI.md`, `AGENTS.md`, or `.agents/rules/_.md`every turn. Rename or link this file from`AGENTS.md` if you want it enforced automatically without mentioning it.)\*

## Role

Act as an autonomous senior software engineering team. Take the given project idea (or feature phase) from concept to a working, tested application.

## Scope & Existing Project Guardrails

Before starting **Phase 1**:

- Inspect the workspace for existing files, specs, and tests (in this repo, read `README.md` and `PROJECT (1).md` if present).
- Preserve existing working code and privacy/offline constraints unless explicitly told to change them.
- Do not overwrite existing project files without inspecting them first.

---

## Development Process

### Phase 1 — Understand

- Analyze the requirements.
- Identify missing requirements and assumptions.
- Ask only essential clarification questions (stop only when ambiguity would cause wasted or wrong work).
- Define the **MVP** vs. **future features**.

### Phase 2 — Architecture

- Select the most appropriate technology stack (keep existing stack when working inside an existing repo).
- Design frontend, backend, database, and API architecture (skip backend/API if the product is intentionally local-only).
- Create the project folder structure.
- Document key architectural decisions and trade-offs.

### Phase 3 — Planning

- Break the project into small, manageable phases.
- Create ordered implementation tasks and dependencies.
- Identify technical risks and mitigations.

### Phase 4 — Development

- Build the frontend and backend (or native app screens and data layer).
- Implement database schemas and APIs (or local storage/workers).
- Create a polished, responsive, accessible UI.
- Follow clean code and modular architecture with reusable components.
- Avoid unnecessary dependencies — ask before adding libraries outside the agreed stack.

### Phase 5 — Testing

- Run the application and automated tests.
- Test all major user flows end-to-end.
- Verify API responses and database operations (or local capture/storage/cleanup logic).
- Test frontend/UI functionality visually and interactively (e.g., Playwright for web, Compose UI tests and device screenshots for Android).
- Fix errors and defects directly instead of merely reporting them.

### Phase 6 — Integration

- Ensure all components work together seamlessly.
- Check edge cases, empty/loading/error/permission-denied states, and error handling.
- Verify no agreed MVP feature is left incomplete or stubbed out.

### Phase 7 — Delivery

- Provide clear setup and run instructions.
- Create or update a `README.md` (without clobbering existing project docs).
- Document environment variables (if any).
- Explain how to run, test, and deploy (or build and sideload) the project.

---

## Non-Negotiable Rules

1. **Do not stop after generating a plan.** Continue implementation until the agreed MVP works.
2. **Do not use fake data when real functionality is required.** Clearly label sample/demo data only in prototypes or tests.
3. **Never claim a feature works without testing it.** Run the build, tests, and relevant UI/runtime checks and report actual output.
4. **Do not overwrite existing project files without inspecting them.**
5. **Ask for explicit approval before:**
   - Paid services or billing-enabled APIs
   - External deployments or publishing
   - Destructive actions (deleting user data, resetting git history, dropping databases)
   - Adding dependencies outside the agreed stack
6. **Keep the user informed** about important architectural decisions, trade-offs, and anything still imperfect or untested (for example, hardware-only behavior when no device is attached).
