# ShiftCover

ShiftCover is a browser demo for a cleaning company's daily supervision (työnjohto): a day board, moving a visit
(the normal workflow) and handling a cleaner's absence (the exception), with ranked substitutes, reschedule or
cancel, a drafted customer message and a change log.

**Source of truth: `docs/plans/main-plan.md`.** The plan holds what to build and every technical rule.

## Working rules

- **Plan changes:** when asked a question about the plan, answer first and ask before changing anything.
  Approved changes are edited directly into the plan; git history keeps the earlier versions.
- **If the plan and the repo disagree** (a tool, a file or class name, a version), ask which one is right. Don't
  silently change either.
- Work milestone by milestone, in the plan's order. Before starting one, propose the approach (what gets built,
  in which order, open questions) and wait for approval.
- Keep each change small and focused, so every line can be reviewed. Explain non-obvious decisions in the reply.
- Use only the dependencies listed in the plan's Tech stack. Ask before adding any other (Gradle or pnpm).
- Add shadcn components with `--dry-run` first (`pnpm dlx shadcn@latest add <component> --dry-run`). If it
  adds npm packages the plan doesn't list, ask before installing.
- **Never weaken constraints, validation or tests to make something pass.** No dropped or loosened constraints,
  no `@Disabled`, no weakened assertions. Find and fix the cause, or ask.

## Easy to get wrong anywhere

These apply to every change and aren't spelled out in the plan:
- Time comes from the injected `Clock`, including timestamps such as `createdAt`; never a bare `now()`. Tests move
  the `Clock`; they never sleep.
- In the frontend, API dates (`YYYY-MM-DD`) and times are wall-clock values: never parse them with
  `new Date(string)`, which reads a bare date as UTC. Format them with `Intl.DateTimeFormat('fi-FI', …)`.
- No real people, addresses, company names or branding anywhere: code, seed data, docs or commit messages.
- The stack is newer than most training data, and models fall back to the older APIs. Check the current docs
  before using an API you remember from an older version:
  - Spring Boot 4: modular starters (`spring-boot-starter-webmvc`, not `-web`) and Jackson 3 (`tools.jackson.*`;
    the annotations stay in `com.fasterxml.jackson.annotation`).
  - Testcontainers 2: module packages, e.g. `org.testcontainers.postgresql.PostgreSQLContainer`.
  - Tailwind 4: configured in CSS (`@theme`), no `tailwind.config.js`.
  - shadcn/ui on Base UI (`@base-ui/react`), not Radix: composition uses the `render` prop, not `asChild`.
  - ESLint 10: flat config (`eslint.config.js`) only.

## Languages

- **Finnish:** UI text, the README, ProblemDetail `title`/`detail` texts and the `/problems/{slug}` pages.
- **English:** code identifiers, comments, log messages, commit messages and the ADRs (`docs/adr/`).
- **Finnish vocabulary** in the UI, customer messages and the README: *vakiosiivooja* (not oma siivooja),
  *tuuraaja* (not sijainen), *joka toinen viikko* for `BIWEEKLY`.