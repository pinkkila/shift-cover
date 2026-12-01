# Implementation plan: Milestone 4 – Polish: the guided demo, the reset and the end-to-end tests

Status: **done** (2026-12-01). The source of truth stays `docs/plans/main-plan.md`. This file only breaks
milestone 4 into small steps that can each be reviewed on their own. If the two ever disagree, the main plan wins and
this file is corrected.

## Goal

At the end of milestone 4, a reviewer who opens the deployed demo, on a phone or at a desk, is guided through it. The
"Kokeile näin" hint says what to try and follows how far the example has got, "Aloita esimerkki" opens the absence
dialog already filled in, and "Nollaa demo" starts everything over after a confirmation. A cleaner's empty row says
"Ei sovittuja käyntejä." instead of looking like missing data. Two Playwright tests prove both main flows at desktop
width and at 375 px, and the build is clean.

**Done when**

- [x] `./gradlew test` and `pnpm lint && pnpm typecheck && pnpm test && pnpm build` pass locally and in CI, and
  `pnpm build` prints no chunk-size warning.
- [x] `pnpm test:e2e` passes: both tests in both projects (desktop and 375 px), with the servers started by Playwright
  and against `docker compose up`.
- [x] Through the API, the scenario state goes `NOT_STARTED` → `IN_PROGRESS` → `COMPLETED`, and a reset brings it back
  to `NOT_STARTED`.
- [x] On the deployed site, at 375 px and at desktop width:
    - the hint in each of its three states, with the scenario date. "Aloita esimerkki" opens the filled-in dialog,
      and saving it turns the hint to "Ainon poissaolo on jo ilmoitettu…";
    - after the whole scenario, "Kaikki Ainon käynnit on hoidettu…" with a working link to Muutosloki;
    - "Nollaa demo" asks first, and then the hint is back at the start and Muutosloki is empty. Back on the
      confirmation resets nothing;
    - every dialog fits at 375 px and closes with Back: the absence dialog (also filled in), the visit dialog with
      each of its sections, the message dialog and the reset confirmation;
    - the console is clean: no errors and no CSP violations.

## In and out of this milestone

**In:** milestone 4 of the main plan (the hint banner with "Aloita esimerkki" and the scenario `state` behind it, the
reset with its confirmation, the loading, empty and error states, the field errors in the forms, every dialog at
375 px, the CSP check, and both E2E tests at both widths), and the reset endpoint `POST /api/demo/reset`, put off
since milestone 1. Also what the earlier milestones handed over: `state` and its tests (milestones 2 and 3), the
bundle size (milestone 2), the clearer empty row (milestone 2b), and the E2E tests on milestone 3's message dialog
and move.

**Out (milestone 5):** the README, the ADRs, the manual test checklist and the screenshots. The README's Oletukset
gets the data range (decision 4), and its Testaus how to run the E2E tests.

**Out (milestone 6, the should items):** among them E2E in CI against compose, which decision 2 prepares for.

## Decisions

All decisions were approved on 2026-12-01: 1–4 before this file was written, 5–10 after its review. The ones that
change the main plan's content (1, 2, 4 and 5–8) are edited into it.

| #  | Decision | Why |
|----|----------|-----|
| 1  | The scenario state, as the main plan words it: `NOT_STARTED` when no absence of Aino's covers the scenario date; `IN_PROGRESS` when one does and a visit with Aino as its vakiosiivooja is still open on the scenario date or later; `COMPLETED` when one does and none is. It goes by the vakiosiivooja: if Bea falls ill after taking visit 1, Liisa's reopened visit keeps the example in progress. One SQL query, together with Aino's ID. Milestone 2's handover, which said "a visit that day", is corrected. | The hint's texts must stay true when the reviewer makes the absence longer than the one day "Aloita esimerkki" fills in. With "that day", "Kaikki Ainon käynnit on hoidettu." would show while her next day's visits are still open. |
| 2  | **The E2E setup.** `pnpm test:e2e` runs Playwright in `frontend/` (the config in `playwright.config.ts`, the tests in `e2e/`). It starts Vite (`pnpm dev --strictPort`) and the backend (`./gradlew bootTestRun`, ready when `/actuator/health` answers), and reuses either one if it is already running. With `E2E_BASE_URL` set, it starts nothing and tests that URL instead, e.g. `docker compose up` on port 8080. Two projects, Chromium only: `desktop` (1280 × 720) and `phone` (375 × 667, touch). One worker, and every test starts with `POST /api/demo/reset`. | One command and a throwaway database (`bootTestRun` uses Testcontainers). `E2E_BASE_URL` lets someone without Java run the tests against the reviewers' compose, and it is what should item 5 needs in CI. Both projects share one backend, and the scenario changes the shared data (a second absence for Aino would be a 409), so the tests run one at a time, each from a fresh demo. For the same reason they are never pointed at the deployed demo: each test resets it for everyone. Chromium only keeps the install to one browser; real phones are checked by hand at every release. |
| 3  | **The bundle size.** `build.chunkSizeWarningLimit: 600` in `vite.config.ts`, with a comment that gives the measurement. Measured on 2026-12-01: 555 kB (174 kB gzipped), of which about 500 kB are libraries the first screen needs (react-dom 207 kB, Zod 83, Base UI 83, react-hook-form 43, TanStack Query 35) and about 56 kB our own code. | Vite's 500 kB is a generic default. Splitting wouldn't make the first load smaller, and the libraries alone are 497 kB, so a library chunk would sit right at the limit. Loading the dialogs lazily would save about 20 kB on the network at the cost of a loading state in every dialog. The new limit is a budget chosen from a measurement: the warning fires again if the bundle grows by about 45 kB. Milestone 2's open check closes here. |
| 4  | **The wording.** A cleaner's row without visits says "Ei sovittuja käyntejä." in both layouts, on any day; it replaces the phone list's "Ei käyntejä.". The hint's second line is "Kokeile myös: avaa mikä tahansa käynti ja siirrä se toiseen aikaan." The data range (visits from six weeks back to four weeks ahead) goes into the README's Oletukset in milestone 5, not into the UI. | On the desktop an empty row looked like missing data. "Sovittuja" says that nothing was agreed for that day, and it is true in every case, also on a past day and for an absent cleaner, so it needs no rule. "Käyntejä", not "aikoja": next to a cleaner's name, "aika" can read as working hours. "Klikkaamalla" didn't fit a phone. The board is empty only beyond the data range, which takes about 20 clicks to reach, and a text in the UI would repeat the backend's range by hand. |
| 5  | `POST /api/demo/reset` answers 204 with no body. It calls `DemoDataService.reset("manual")`, the same code as the startup and the nightly job, which already logs `demo.reset trigger=manual …`. | The main plan's reset. There is nothing to return: the client fetches everything again (decision 8). Anyone may reset the shared demo by design, since the button does it, so the endpoint needs no protection the button doesn't have: a request from another site can do nothing a visitor can't. Rate limiting stays out of scope (main plan). |
| 6  | **The "Kokeile näin" hint** is a box on Päivänäkymä above the date navigation, as in the sketches, and not on Muutosloki. One pure function builds its texts from `/api/demo/scenario`, as the main plan words them, with the date formatted from the scenario date ("ma 30.11."). The name is written as "Ainon": the example is always about Aino, and the rule against inflecting names is about names the code doesn't know. "Aloita esimerkki" shows only in `NOT_STARTED`; in `COMPLETED`, "Muutosloki" is a link to the log. The hint is refetched after every change and every reported absence, like the board. While the scenario loads, a skeleton of the hint's height keeps the board from jumping. If loading fails, the hint is left out: the board shows the error where it needs the date. | The hint is the reviewer's first minute. On Muutosloki it would only push the log down. The frontend owns the Finnish texts and the dates, as everywhere else (main plan). The demo is shared, so the state can change under the reviewer; refetching after each change and on focus (TanStack's default) keeps the hint true. |
| 7  | **"Aloita esimerkki"** first replaces the board's date with the scenario date, as opening a visit from the panel does, and then pushes `?dialog=example`. That opens the same absence dialog with Siivooja (the scenario's `cleanerId`), Alkaen and Päättyen (the scenario date) and Sairauspoissaolo filled in; the reviewer still presses "Tallenna". The form waits for the scenario before it mounts, so its defaults are the example's. | The main plan's "opens this dialog already filled in". It is in the URL like every other dialog, so Back closes it and a reload keeps it filled in, with nothing kept in memory. Replacing the date first puts the four visits that turn "Avoin" on the board behind the dialog. |
| 8  | **"Nollaa demo"** is a button in the header on both views: next to the title on a phone, at the right on desktop. Its confirmation is `?dialog=reset`, pushed like the other dialogs; it is the only dialog that Muutosloki keeps in its URL. It is shadcn's `alert-dialog` (Base UI's AlertDialog), after a dry run; if that adds an npm package, the existing `dialog` instead. The texts: "Nollataanko demo?", "Kaikki muutokset poistuvat kaikilta kokeilijoilta.", "Nollaa demo" (destructive) and "Peruuta". After the reset the dialog closes, every query is fetched again, and a toast says "Demo nollattiin." The view and the date stay as they were. A 500 gets the usual toast with its `errorId`; a network error shows its message in the dialog. | The main plan's header and texts, and its rule that Back closes every dialog on a phone. An alert dialog announces itself as one and doesn't close on a tap outside it, which suits a destructive confirmation. Every query is fetched again because a reset changes every ID. Staying where the reviewer was is the least surprise, and "Aloita esimerkki" takes them to the scenario. |
| 9  | A cleaner's visits are a group named after the cleaner (`role="group"`, labelled by the name), in the timeline and in the phone list. | Screen readers hear whose visits they are, and the E2E tests find "Bea's row" by role and name in both layouts, without test IDs. |
| 10 | **The two E2E tests**, written to work on any day, also on a weekend, when the scenario is on Monday. **1.** The board → "Aloita esimerkki" → the dialog filled in → "Tallenna" → the hint says the absence is reported → the first open visit in the panel → the top suggestion, whose name the test reads from its "Valitse …" button → the message dialog with that name → "Valmis" → the visit on that cleaner's row with "Tuuraaja". **2.** Bea's first visit (the scenario day is fixed, so the test can name her) → `page.goBack()` → the dialog is closed and the board still shows the scenario date → the visit again → its first suggested time, read from its button → the message → "Valmis" → the board on that time's day, with the visit at that time on Bea's row. | The main plan's two flows, plus a look at the hint after saving. The suggestions and the free times depend on today, so the tests read them from the page instead of expecting fixed values; `DemoScenarioTests` already pins the scenario's details. On a weekend the first free time can be on the scenario day itself, and the test holds either way. |

## Step order

The backend comes first (step 1), because the hint and the reset button need it. Then the hint (step 2) and the reset
(step 3), each tried in the browser before the next. Then the board's polish (step 4), which also gives the E2E tests
the named rows, and the E2E tests last (step 5), on the finished UI. Each step is one commit that you review before I
go on, and after every step the relevant checks pass.

**Tracking:** tick a box when its item is done. A step is done when its **Done when** box is ticked (or, for a step
without one, all its boxes).

---

### Step 0 – Plans

- [x] This file.
- [x] Decisions 1, 2 and 4 in the main plan: the states' definitions, the hint's second line (also in the sketch),
  the empty row, how the E2E tests run, and the data range in the README's Oletukset.
- [x] Milestone 2's handover corrected (decision 1), and milestone 1 marked done.
- [x] After the review: decisions 5–8 in the main plan (the reset endpoint, the hint, `dialog=example` and
  `dialog=reset` in the URL, and the reset confirmation).

### Step 1 – The demo API: the scenario state and the reset

- [x] `ScenarioState` (`NOT_STARTED`, `IN_PROGRESS`, `COMPLETED`) and `state` in `DemoScenario`. `ScenarioQuery`
  reads Aino's ID and the two facts of decision 1 in one SQL query.
- [x] `POST /api/demo/reset` in `DemoController` (decision 5).
- [x] **Tests:**
    - `DemoScenarioTests`, along the script it already goes through: `NOT_STARTED` before the absence,
      `IN_PROGRESS` after it and after visits 1, 2 and 4, and `COMPLETED` once visit 3 is moved. Then
      `POST /api/demo/reset` → 204 and `NOT_STARTED`, and a visit ID from before it is a 404. The tests are
      transactional, so the reset is rolled back with everything else.
    - `ScenarioStateTests`, the cases off the straight path. They cancel visits to reach `COMPLETED` quickly.
        - With `COMPLETED` reached, another cleaner's absence leaves it `COMPLETED`. Then Bea, who took Liisa's
          visit, falls ill on the scenario date, and the reopened visit makes it `IN_PROGRESS` again.
        - A longer absence (Tuesday to Monday): when the scenario date's visits are handled, the later open visits
          keep it `IN_PROGRESS`, and it turns `COMPLETED` only when they are handled too.
        - An absence of Aino's that starts the day after the scenario date leaves it `NOT_STARTED`.
    - Checked by breaking the query on purpose: going only by the scenario date, by the assigned cleaner, or by any
      open visit each fails the test written for it.
    - `DemoControllerTests`' expected answer gets `"state": "NOT_STARTED"`.

### Step 2 – Frontend: the hint and "Aloita esimerkki"

- [x] `state` in `ScenarioSchema`.
- [x] One pure function for the hint's texts (decision 6), and one for the example's form values (decision 7).
- [x] `dialog=example` in `url-state.ts`: the date replaced, then the dialog pushed with its mark (decision 7).
- [x] `AbsenceDialog` opens for `absence` and for `example`. For `example`, the form waits for the scenario and
  starts from the example's values.
- [x] The hint on Päivänäkymä: its skeleton, "Aloita esimerkki" and the link to Muutosloki (decision 6).
- [x] `["scenario"]` is refetched by `refreshVisits` and after a reported absence.
- [x] **Vitest:** the three texts, on a weekday and on a Saturday whose scenario is on Monday; the example's URL steps
  (the date replaced, the dialog pushed and marked, kept after a reload, closed with Back); the example's form values.
- [x] **Done when:** in the browser at both widths, "Aloita esimerkki" → the filled-in dialog → "Tallenna" → the
  second text, and after the whole scenario, the third with its link.

### Step 3 – Frontend: "Nollaa demo"

- [x] `pnpm dlx shadcn@latest add alert-dialog --dry-run`, and installed only if it adds no npm package
  (decision 8). It added only `alert-dialog.tsx` (its one dependency, `cn`, was already installed), and it has no
  English labels to translate.
- [x] `dialog=reset` in `url-state.ts`: it opens on either view, and Muutosloki keeps it in its URL while it still
  drops every other dialog.
- [x] `useResetDemo()`: the POST, then every query fetched again.
- [x] The header button and the confirmation, with "Nollataan…" while the reset runs, the toast after it, and the
  errors of decision 8.
- [x] **Vitest:** the reset dialog's URL on both views, and the other dialogs still dropped on Muutosloki.
- [x] **Done when:** in the browser at both widths and on both views: the confirmation → the reset → the hint's
  first text and an empty Muutosloki. Back on the confirmation closes it and resets nothing.

### Step 4 – The board's rows, the states and the bundle

- [x] "Ei sovittuja käyntejä." on every row without visits, in both layouts (decision 4).
- [x] The rows as named groups (decision 9). In the phone list the group is inside the list item, so the list stays a
  list.
- [x] The states, gone through in the code, and fixed where something was missing: the board (loading, error, an
  empty day, a weekend), the panel, Muutosloki, the hint, the visit dialog's sections (loading, error, nobody free, no
  free times), and both forms' field errors, from the form's own rules and from the server's `errors[]`.
    - Found: a failed refetch, e.g. on focus while the server restarts, replaced a working board, panel, log or
      hint with an error. TanStack Query keeps the last data when a refetch fails, so they now show what they have
      and show the error only when there is nothing to show. The visit dialog's suggestions and free times keep
      showing the error, because the supervisor is about to act on them.
    - Everything else was already there.
- [x] The hint as shadcn's `Alert` (the shadcn rule for callouts), with `role="note"` instead of the component's
  `role="alert"`, which would make a screen reader announce the hint every time it changes. Approved on 2026-12-01
  after step 3.
- [x] `chunkSizeWarningLimit` with its comment (decision 3), measured again after steps 2–4: 563 kB (176 kB gzipped),
  of which about 63 kB is our own code, so the warning fires again after about 35 kB more. Milestone 2's open check
  is ticked.
- [x] **Done when:** `pnpm build` prints no warning, and a part-timer's day without regular customers shows "Ei
  sovittuja käyntejä." in both layouts.

### Step 5 – Playwright: the setup and the two flows

- [x] `pnpm add -D @playwright/test` (Playwright is in the main plan's Tech stack), and
  `pnpm exec playwright install chromium`. Playwright 1.65.1; the browser goes to Playwright's own cache in the home
  directory, not into the repo.
- [x] `playwright.config.ts` and the `test:e2e` script (decision 2). Vitest leaves `e2e/` alone, `tsconfig.node.json`
  type-checks the config and the tests, and `.gitignore` and `.dockerignore` leave out Playwright's reports.
    - `vite.config.ts` takes `defineConfig` from `vitest/config` (Vite's, with the types of the `test` options), for
      the exclusion. ESLint refuses the other documented way, a triple-slash type reference.
- [x] A fixture that resets the demo before each test (`e2e/fixtures.ts`).
- [x] The two tests (decision 10, `e2e/flows.spec.ts`), finding everything by role and Finnish name, with no test IDs
  and no fixed waits.
    - The visit dialog is found by one of its sections ("Tuuraajat", "Siirrä toiseen aikaan"): its name is the
      customer's, and a Base UI toast is a dialog too, so the first run found two after the absence's toast.
    - Checked by breaking the app on purpose: without the "Tuuraaja" badge the first test fails, and with "Valmis"
      staying on the old day after a move the second one does; each break fails only its own test.
- [x] **Done when:** `pnpm test:e2e` passes, 2 tests × 2 projects, both with the servers started by Playwright and
  with `E2E_BASE_URL=http://localhost:8080` against `docker compose up --build`. Both passed on 2026-12-01: about
  14 s with the servers started by Playwright, 6 s against compose.

### Step 6 – Redeploy and verify milestone 4

- [x] Merge to `main` → CI publishes the image → pull and `up -d` on the server. Checked on 2026-12-01: the live
  page loads the same bundle as the local build (`index-Dw9uw8a6.js`), and `/api/demo/scenario` answers with its
  `state`. CI passed on `main`, since the image job runs only after both test jobs.
- [x] On a phone and in a private window: the "Done when" list at the top. `curl -I` still shows the Caddyfile's
  headers: checked on 2026-12-01 (the CSP, HSTS, `nosniff`, the referrer and permissions policies, and no
  `Server`).
    - Found after the release check: Chrome's console showed one CSP violation (`script-src`, blocked `eval`). It
      was Zod 4's probe for `new Function`, which Zod catches but Chrome still reports. `z.config({ jitless: true })`
      in `src/lib/zod-config.ts` turns the probe off; `main.tsx` imports it first, because Zod probes when the first
      schema is created, as the modules load. Checked with the production build under the Caddyfile's CSP: the
      violation before the fix, no console messages after. Live from the next deploy.

---

## Handed over to milestone 5

- The README's Testaus: run `pnpm exec playwright install chromium` once, then `pnpm test:e2e`, or set `E2E_BASE_URL`
  to test `docker compose up`; never the deployed demo, because each test resets it.
- The README's Oletukset: the data range (decision 4).
- The manual test checklist: the hint's three states, the reset, and Back on every dialog.
- Before the README: whether the AI-agent tooling files stay tracked (`frontend/.agents/`, `frontend/.junie/`,
  `frontend/skills-lock.json`).

## Handed over to milestone 6

- Should item 5 (E2E in CI against compose) runs `pnpm test:e2e` with `E2E_BASE_URL` (decision 2).
- In that run, the tests also apply the Caddyfile's CSP to every response and fail on any console error or CSP
  violation, which would have caught Zod's probe (step 6). Only against the production build: Vite's own dev scripts
  break a strict CSP, so it can't run against the dev server.

## Things to check while implementing

- [x] `alert-dialog`'s npm packages (`--dry-run`), and that it closes with Back like the other dialogs.
- [x] `@playwright/test` with pnpm 11 and Node 26: whether it needs a build-script approval (`allowBuilds` in
  `pnpm-workspace.yaml`). It doesn't: it has no install scripts, and the browser is installed separately.
- [x] `bootTestRun` under Playwright: how long it takes to start, and that the app and its Testcontainers Postgres
  stop when the tests end. The Gradle daemon runs the app, so if it keeps running, `--no-daemon`. It starts in
  about ten seconds with a warm Gradle daemon, and `SIGTERM` stops it: port 8080 is free a few seconds after the
  run, and Testcontainers' cleanup container removes Postgres and then itself. No `--no-daemon` needed.
- [x] How long a reset takes on the full seed, for the button's "Nollataan…" and for each test's start. Well under
  a second: a whole E2E test, reset included, takes 1.1–2 s.
- [x] The hint at 375 px: that the open visits panel still shows near the top of the page.
