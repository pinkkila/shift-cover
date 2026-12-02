# Implementation plan: Milestone 5 – Docs: the README, the ADRs and the screenshots

Status: **in progress** (started 2026-12-02). The source of truth stays `docs/plans/main-plan.md`. This file only breaks
milestone 5 into small steps that can each be reviewed on their own. If the two ever disagree, the main plan wins and
this file is corrected.

## Goal

At the end of milestone 5, a reviewer who opens the repository finds a Finnish README whose first screen gives the
demo link, a screenshot and three steps to try, followed by exactly what the assignment asks for, each under its own
word: the problem, the most important choices, the testing and what is unfinished, then how to start the demo
locally. Five short ADRs in English hold the reasons behind the choices. Every fact in them is true of the code as it
is, and the start instructions work on a clean machine.

**Done when**

- [ ] The README follows decision 6. From its title, a 1440 × 900 browser window shows the demo link, the desktop
  screenshot at full width and the start of Kokeile näin (decision 4, as revised in step 5).
- [ ] Every fact in the README and the ADRs has been checked against the code or by running it (decision 8), and
  every link and image works on GitHub.
- [ ] The Käynnistysohje works from a fresh clone, and its pnpm part on a clean Node 26 (decision 10).
- [ ] The manual test checklist has been run once on the deployed demo, on a phone and in a private window
  (decision 11).
- [ ] `./gradlew test` and `pnpm lint && pnpm typecheck && pnpm test && pnpm build` still pass.

## In and out

**In:** milestone 5 of the main plan (the README, five ADRs, the manual test checklist, the screenshots), what
milestone 4 handed over (the README's Testaus and Oletukset, the checklist's items, the AI-agent tooling files), and
closing milestone 4b.

**Out:** no code change and no new dependency. The screenshot script uses the Playwright that is already installed,
and it stays outside the repository (decision 3). The should items are milestone 6; until they land, the README lists
them as unfinished (decision 12).

## Decisions

All decisions were approved on 2026-12-02: 1–5 before this file was written, 6–12 after its review.

| #  | Decision | Why |
|----|----------|-----|
| 1  | **The AI-agent tooling files leave the repository:** `frontend/.agents/` (the copy of shadcn's skill), the `frontend/.claude/` and `frontend/.junie/` folders with their symlinks to it, and `frontend/skills-lock.json`. They go into `frontend/.gitignore`, so they stay on disk for the IDE. `CLAUDE.md` and `docs/plans/` stay tracked. | The skill is about 20 files of shadcn's own text and images, not this project's work, and a reviewer who opens `frontend/` sees them before `src/`. `CLAUDE.md` and the plans are this project's own working rules and decisions. |
| 2  | **Four parts beyond the main plan's checklist,** each a few lines: (a) a one-line stack summary in item 1; (b) "Koodin rakenne", where things live; (c) "Julkaisu", how the demo is deployed; (d) in item 4, a link to `docs/plans/` (in English), where every decision has its reasons. | Reviewers look at the code last and in a hurry, so (a) and (b) take them straight to the core: `ScheduleRules`, `SubstituteRanker`, `SlotFinder` and `VisitService`. (c) shows how the demo was put into use, not only built. (d) points from the five ADRs to the rest of the decisions. **Revised on 2026-12-03, after step 9:** (c) is dropped; you decided that the README doesn't describe the deployment. The step 8 commit was amended before it was pushed, so the section is in no commit. |
| 3  | **Screenshots, not a GIF.** PNG files in `docs/images/`, taken by a one-off Playwright script that drives local `docker compose up` (the production build) through the scenario. The script stays outside the repository. | Fixed sizes, sharp text, and no browser frame or personal tabs. A screenshot can be read at leisure; a GIF is several megabytes, needs a recording tool, and the live demo is one click away. The pictures are re-taken only if the UI changes, so a script in the repository would be one more thing to maintain. |
| 4  | **Item 6 is "Keskeneräistä ja jatkokehitys"**, and the one-screen rule covers items 1–2 only (a change to the main plan). | The assignment asks for "mahdollisista keskeneräisistä asioista", so the README answers under that word. The should items aren't built yet: for example, every error's `type` URI points to a `/problems/{slug}` page that is a 404 today. The README must say so rather than imply the pages exist. Seven sections and a screenshot can't fit one screen; the title, the link, the screenshot and the steps to try can, and they are what the first minute needs. **Revised in step 5:** measured at GitHub's sizes, items 1–2 end at about 1030 px with the screenshot at the column's full width, and they fit only with a 640 px screenshot whose text is about 7 px. The screenshot stays at full width, and the first screen shows the title, the link, the screenshot and the start of Kokeile näin; the board is what convinces, so it must be readable. |
| 5  | **I draft the Finnish text, one part per step, and you rewrite it freely.** Plain Finnish, short sentences, in the first person singular ("valitsin", "oletin"). | The README is yours, and you will be asked about it, so each part is small enough to rewrite before the next one. |
| 6  | **The README's outline.** 1. Title, one sentence, the demo link, the stack line and the desktop screenshot. 2. **Kokeile näin:** three steps, no login (fictional data only), the demo is shared and resets every night (the main plan's sentence), then the two phone screenshots. 3. **Ongelma.** 4. **Tärkeimmät valinnat:** the five ADR lines, the two choices without an ADR (one Docker image; Vite instead of Next) and the link to `docs/plans/`. 5. **Testaus.** 6. **Keskeneräistä ja jatkokehitys.** 7. **Käynnistysohje.** Then, for readers who want more: **Koodin rakenne**; **Virheenkäsittely, lokitus ja validointi**; **Tietosuoja**; **Oletukset**; **Manuaalinen testilista**; and one line for the MIT licence. (Julkaisu, between Oletukset and the checklist, was dropped after step 9; see decision 2.) | The assignment's four asks (the problem, the choices, the testing, the unfinished things) are items 3–6, in its own order. The code map leads the extra parts, because a developer opens the code next. |
| 7  | **The ADRs:** `docs/adr/0001-….md` to `0005-….md`, in English, as the main plan lists them. Each has a title, `Status: Accepted` and the date the decision was made (2026-11-29 for all five, when the main plan was written; checked against the git history), then Context, Decision, Rejected alternatives and Consequences, with links to the code it describes. About one screen each. Later refinements, such as the break rule of milestone 2b, are part of the text, not new ADRs. | Context, decision, rejected alternatives and consequences are what the main plan asks for. The links let a reviewer check a claim in one click. The decisions were made with the main plan; the ADRs write them down in a form that can be read on its own. |
| 8  | **Every fact is checked, and nothing drifts.** Each step checks its claims against the code or by running the command, and quotes UI texts exactly as the components write them. No numbers that change with the code, such as test counts: the README says what is tested, not how many tests there are. Numbers that a test pins (e.g. 75–90 % of visits with a tuuraaja) may be quoted. The vocabulary of `CLAUDE.md` (vakiosiivooja, tuuraaja, joka toinen viikko) holds, and the working facts are written as the demo's own assumptions (Oletukset). If drafting finds the code and the plan disagreeing, I stop and ask instead of writing around it. | A README that is wrong about its own code costs more trust than a missing section. Counts would be stale after milestone 6's tests. |
| 9  | **The three screenshots,** all from one run of the scenario, in a reviewer's order. Phone, 390 × 844: `phone-substitutes.png`, the visit sheet of Aino's first open visit after the absence (the ranked tuuraajat with their reasons, the top "Valitse"), and `phone-message.png`, the message dialog after choosing the top suggestion. Shown side by side under Kokeile näin, about 300 px wide each. Desktop, 1280 × 800: `day-board.png`, the board right after that, with Aino "Poissa", three "Avoin" visits, one "Tuuraaja" visit and the panel with three open visits. All at 2× pixel density, each file under 1 MB. Finnish alt texts. | The desktop shot shows the board's statuses and the waiting work at once. The phone pair shows what the demo is for: suggestions that say why, and the drafted message at the end, on a phone. 2× keeps the text sharp on high-density screens. 390 × 844 is a common phone size; the E2E tests' 375 × 667 remains the small-phone check. |
| 10 | **The Käynnistysohje lists what each start needs.** For `docker compose up`: Docker with Compose; the first start builds the image, and the README says about how long that takes (measured). For development: JDK 25 (Gradle can't download one: `settings.gradle` has no toolchain resolver), Docker running (the dev Postgres and Testcontainers), Node 26 and pnpm through Corepack, with the same command as the Dockerfile (`npm install --global corepack@0.36.0 && corepack enable`), since Node 25 and newer no longer bundle Corepack. Corepack then takes pnpm's version from `packageManager`. **Verified** by `docker compose up` from a fresh clone in a temporary folder, by the Corepack commands and `pnpm install --frozen-lockfile` in a clean `node:26` container, and by the Java side on this machine. | The checklist's commands alone fail on a fresh Node 26 (there is no `pnpm`), without Java 25, and without Docker. A reviewer whose start fails sees an unfinished project, whatever the demo does. |
| 11 | **The manual test checklist**, in Finnish, as checkboxes, in the README. Both flows on real phones (an iPhone with Safari, an Android phone with Chrome) and on desktop in a private window; the hint's three states; "Nollaa demo", where Back on the confirmation resets nothing; Back closes every dialog (the absence, the example, the visit, the message, the reset) and stays in the demo; "Kopioi viesti" pastes the text; a past day, a weekend and a row without visits; on the deployed site, HTTPS, the response headers (`curl -I` or securityheaders.com), a console without errors or CSP violations, `/actuator/health` with only the status and `/actuator` a 404. It runs once on the deployed demo in step 11; the results go into this file, not the README. | The main plan's list (phone width, the reset, the headers) and milestone 4's handover (the hint's three states, the reset, Back on every dialog). The E2E tests run Chromium only, so WebKit and real phones are checked by hand; that is how milestone 4b found the iPhone's date fields. |
| 12 | **Milestone 5 before 6, and the README describes what exists.** What milestone 6 will add (JSON logs, the `/problems/{slug}` pages, the log-capture and concurrency tests, E2E in CI) is listed under Keskeneräistä, and milestone 6 updates the README as each item lands. | The README is a must, because the assignment asks for it; the should items are cut from the bottom if time runs short. The README must be true without them. |

## Step order

The repository is cleaned first (step 1). The ADRs come before the README (steps 2–3), so its links point at files
that exist. The screenshots come before the README's first screen, which shows them (step 4). The README is then
drafted part by part (steps 5–10), and step 11 reads it through once, merges, and runs the checklist on the deployed
demo. Each step is one commit that you review, and rewrite where you want, before I go on.

**Tracking:** tick a box when its item is done. A step is done when its **Done when** box is ticked (or, for a step
without one, all its boxes).

---

### Step 0 – Plans

- [x] This file.
- [x] Milestone 4b closed: its status "done", and step 9's open box ticked, with a note that the check was made and led
  to decisions 9–12 and steps 10–15.
- [x] The main plan:
    - the README checklist: decisions 2, 4, 6 and 10;
    - `docs/images/` in the repository layout;
    - milestone 5's line: screenshots, not a GIF (decision 3);
    - the logging table's example, `demo.reset … customers=120 visits=720`, to the seed's current size (about 90
      customers and 540 visits).

### Step 1 – The AI-agent files out of the repository

- [x] `frontend/.gitignore`: `/.agents/`, `/.claude/`, `/.junie/` and `/skills-lock.json` (decision 1), and
  `git rm -r --cached` on the four (24 files).
- [x] **Done when:** `git ls-files frontend` lists none of them, they are still on disk, and the frontend checks pass.

### Step 2 – ADRs 0001 and 0002: the persistence and the safety nets

- [x] **0001:** Spring Data JDBC aggregates and `JdbcClient` read queries instead of JPA.
- [x] **0002:** the database safety nets: the exclusion constraints against double booking and overlapping absences,
  optimistic locking against stale screens (the client's `version`), and the change and its change event in one
  transaction.
- [x] **Done when:** both follow decision 7, and every claim is checked against the code and links to it.
    - All five decisions were already in the main plan's first version (2026-11-29), so that is every ADR's date.
    - 0002 says that a test with two truly concurrent requests is still to be written (should item 4).

### Step 3 – ADRs 0003–0005: the ranking, the shared demo and the messages

- [x] **0003:** substitute ranking as a pure function over the shared `ScheduleRules`, with the simple travel-time
  model.
- [x] **0004:** one shared demo with data generated relative to today, the nightly reset and the day-level "past"
  rule.
- [x] **0005:** a drafted customer message instead of sending, and how sending would be added (the outbox).
- [x] **Done when:** as in step 2.
    - The rejected alternatives are those the plans weighed: a routing API and a shown score (0003); seed data in
      Flyway, per-visitor sandboxes, an hour-level "past" rule and a reset at 03.00 (0004); sending from the request
      and storing the drafts (0005). One more in 0003, the rules in SQL, follows from the plan's rule that the
      suggestions and the save use the same code.

### Step 4 – The screenshots

- [x] The one-off script (decision 3) against local `docker compose up --build`: a reset, then the scenario in
  decision 9's order.
    - Aino's absence is reported through the API, not the dialog, so its toast can't land in a picture. The rest
      goes through the UI: the panel's first open visit, its top "Valitse", then the board.
    - The desktop shot is cut where the page's content ends (1280 × 698) instead of the full 800, so the empty
      white below the board doesn't push the README's Kokeile näin down.
- [x] The three PNGs in `docs/images/`: `day-board.png` (2560 × 1396, 206 kB), `phone-substitutes.png` and
  `phone-message.png` (780 × 1688; 98 and 184 kB).
    - Framed in step 5: on GitHub's white page the white phone sheet's edges vanished, and the pair read as one
      image. GitHub strips CSS from README images, so the script now draws a thin grey frame (1 px, `#d1d9e0`, 12 px
      corners, transparent outside) around every capture: 2564 × 1400 and 784 × 1692, 217, 102 and 199 kB. The
      captures inside the frames are byte-identical to the unframed ones.
- [x] **Done when:** each file is under 1 MB and sharp at 2×, nothing is cut off, and the desktop shot shows
  "Poissa", "Avoin" and "Tuuraaja" at once.

### Step 5 – README: the first screen (items 1–2)

- [x] The title, the sentence, the demo link, the stack line and `day-board.png`.
- [x] Kokeile näin: the three steps, the line on no login, the shared demo's sentence, and the phone pair.
    - The steps were followed word for word in a browser against local `docker compose up` (the same code as the
      deployed demo, which step 11's checklist covers): four visits open, the reasons, "Kopioi viesti" copies the
      text, the four situations (the visit nobody can take opens "Siirrä toiseen aikaan" by itself and moves), a
      move from the board, Muutosloki, and "Nollaa demo".
    - Measured with GitHub's markdown sizes at 1440 × 900: with the desktop shot at the column's full width (~870
      px), "Kokeile näin" starts at about 740 px and items 1–2 end at about 1030 px. Only a 640 px shot lets them fit,
      and the board's text is then about 7 px. You chose the full width (decision 4 revised).
- [x] **Done when:** from the title, a 1440 × 900 window on GitHub shows the demo link, the screenshot at full width
  and the start of Kokeile näin, and the steps work as written (on the deployed demo in step 11).
    - On GitHub (`dev`, 2026-12-03) the README column is 838 px wide. From the title, the first screen shows the
      link, the stack line, the screenshot, "Kokeile näin" (722 px) and steps 1–2 (step 2 ends at 900 px). All three
      images load, the screenshot links to the demo, and the phone pair sits side by side.
    - Found there: the phone pair read as one wide image, 4 px apart and the sheet's white edges invisible. The
      pictures got a frame (step 4), and the pair a wider gap (`&nbsp;&nbsp;`). Checked on GitHub again: the gap
      is 17 px, and the frames show. GitHub's image CDN served the old files for a few minutes after the push.

### Step 6 – README: Ongelma and Tärkeimmät valinnat (items 3–4)

- [x] Ongelma: why the sick-call morning, and why it matters when the service promise is a vakiosiivooja.
    - It also names the demo's workflow (a move at the customer's request) and its exception (an absence) in the
      assignment's own words, "työnkulku" and "poikkeustilanne".
- [x] Tärkeimmät valinnat: one line per ADR with its link, the two choices without an ADR, and the link to
  `docs/plans/`.

### Step 7 – README: Testaus, Keskeneräistä ja jatkokehitys, Käynnistysohje (items 5–7)

- [x] Testaus: what each level tests and how to run it (`./gradlew test`, `pnpm test`, and `pnpm exec playwright
  install chromium` once, then `pnpm test:e2e`, or with `E2E_BASE_URL` against `docker compose up`; never against the
  deployed demo, because each test resets it). What CI runs, and that the E2E tests run locally for now.
- [x] Keskeneräistä ja jatkokehitys: the should items not yet built (decision 12), the known simplifications, the
  main plan's out-of-scope list and the next steps (sending through the outbox of ADR 0005, among others).
    - The next steps come from the ADRs' consequences: the outbox (0005), a rolling job for the visits and an
      hour-level "past" rule (0004), and a login, so that the change log says who made a change.
    - The known simplifications (visits once a month, one-off cleanings) are left to Oletukset (step 9), so they
      aren't listed twice.
- [x] Käynnistysohje (decision 10).
- [x] **Done when:** every command in Testaus has been run once as written, and decision 10's three checks pass.
  Checked on 2026-12-03 in a fresh clone of `dev`:
    - `./gradlew test`: 334 tests, no failures, 25 s. `pnpm test`: 248 tests. `pnpm test:e2e`: 4 tests (both flows
      at both widths), starting its own backend and Vite. With `E2E_BASE_URL` against the clone's compose: 4 tests.
    - `docker compose up` with a new volume (its own project name, so your volumes stayed untouched): the image
      built in 92 s with `--no-cache`, with the base images pulled and Gradle's and pnpm's download caches warm, and
      the app was healthy 5 s after starting. An empty machine downloads more, hence "muutaman minuutin".
    - A clean `node:26` container has no `pnpm` until the two Corepack commands. Then Corepack fetched pnpm 11.29.0,
      the `packageManager` version, and `pnpm install --frozen-lockfile` and `pnpm build` passed. Without a terminal
      Corepack only prints that it is downloading; in a terminal it asks first.
    - `./gradlew bootRun` started the dev Postgres from `backend/compose.yaml` and was healthy after 8 s, on this
      machine whose default Java is 21: Gradle found the installed JDK 25 itself. `pnpm dev` served the app on 5173
      and proxied `/api`.
    - Found while checking: the command blocks used `cd backend && …` then `cd frontend && …`, which fails when run
      in order in one terminal. Each block now names its directory in a comment instead.

### Step 8 – README: Koodin rakenne

- [x] Koodin rakenne: the backend's feature packages (with `scheduling` as the core), the frontend's folders, the
  E2E tests, `deploy/` and `docs/`, with links.
    - A `---` line before it marks where the parts for readers who want more begin.
- Julkaisu: written in this step, then dropped after step 9 (decision 2 revised). The step 8 commit was amended
  before it was pushed, so no commit has the section.

### Step 9 – README: Virheenkäsittely, lokitus ja validointi; Tietosuoja; Oletukset

- [x] The three parts as the main plan's README checklist lists them, each checked against the code.
    - Oletukset also names the travel-time estimate (straight line × 1.3, 25 km/h, 10 minutes for parking), which the
      main plan's list leaves out but a supervisor would want to know. Tietosuoja names the law as the main plan
      does, and only for the point it makes.
- [x] Oletukset includes the data range: visits from six weeks back to four weeks ahead (milestone 4's handover).

### Step 10 – README: Manuaalinen testilista

- [ ] The checklist of decision 11.

### Step 11 – Release: the README on GitHub and the checklist's first run

- [ ] The whole README read once from top to bottom: no repetition between parts, the vocabulary as in decision 8,
  and the first screen as in decision 4.
- [ ] Merge to `main`. CI also publishes a new image, but nothing in it changed, so the server needs no pull.
- [ ] On GitHub: the images, every link (to the ADRs, `docs/plans/` and the code), the anchors of the Finnish
  headings, and the tables.
- [ ] The manual test checklist on the deployed demo (decision 11). What it finds is fixed, or written down here.

---

## Handed over to milestone 6

- Each should item updates the README where it lands: its line under Keskeneräistä goes; JSON logs and the
  `/problems/{slug}` pages go into Virheenkäsittely, lokitus ja validointi; the log-capture and concurrency tests and
  E2E in CI go into Testaus; and the manual test checklist gets "a `/problems/{slug}` page opens".
- Should item 4 (the concurrency test) also replaces ADR 0002's last line, "A test with two truly concurrent requests
  is still to be written".

## Things to check while implementing

- [x] How a Playwright script outside the repository finds `@playwright/test`, since Node resolves packages from the
  script's own folder. If it can't, the script runs from an ignored path in `frontend/` and is deleted afterwards.
  It can: `createRequire` with `frontend/package.json` as the base loads it from `frontend/node_modules`.
- [x] That the desktop shot holds the whole board without scrolling at 1280 × 800, and each PNG's size. The page is
  698 px high, and every file is under 210 kB.
- [ ] How GitHub renders two images side by side (`<img width>`), relative links into `docs/`, and the anchors of
  headings with ä and ö.
- [x] Corepack on a clean Node 26: whether it asks before downloading pnpm, and that it picks the version from
  `packageManager`. It does both (step 7).
- [x] How long the first `docker compose up` takes from a fresh clone, for the README. With Docker's build cache
  warm it took 54 s in step 4, so step 7 measures a cold build (`--no-cache`): 92 s.
- [ ] Every UI text the README quotes, against the components.
- [ ] The ADRs' decision dates, against the git history of the main plan.
