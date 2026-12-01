# Implementation plan: Milestone 2 – The core exception

Status: **done** (2026-12-01). The source of truth stays `docs/plans/main-plan.md`. This file only
breaks milestone 2 into small steps that can each be reviewed on their own. If the two ever disagree, the main
plan wins and this file is corrected.

## Goal

At the end of milestone 2, a reviewer can do the demo's exception on the deployed site, on a phone too: report
Aino's absence for the scenario date, see her four visits turn "Avoin" and appear in the Avoimet käynnit panel,
open one, see the substitutes ranked with their reasons and the blocked ones with why, choose one, and see the
visit move to that cleaner's row with the "Tuuraaja" badge. Conflicts come back as clear 409 and 422 messages.

**Done when**

- [x] `./gradlew test` and `pnpm lint && pnpm typecheck && pnpm test && pnpm build` pass locally and in CI.
- [x] `DemoScenarioTests` proves every branch of the scenario through the API, in the order a reviewer goes
  through the visits.
- [x] On the deployed site, at 375 px and at desktop width: report Aino's absence → a toast with the number of
  open visits → the panel lists her four visits by time → visit 1 suggests Bea first, with her reasons, then
  Dani, and the blocked cleaners with theirs → choosing Bea moves the visit to Bea's row with "Tuuraaja" →
  visits 2 and 3 go to Dani and Eero the same way; visit 4 has nobody free; Back closes the visit dialog and
  leaves the board open.
- [x] A stale version gives the "Tilanne muuttui" message and refreshes the suggestions.

## In and out of this milestone

**In:** milestone 2 of the main plan (absence → flagged visits → ranker and the action checks → open visits
panel and visit dialog → reassign with 422/409 handling, `DemoScenarioTests`), and what milestone 1 handed over:
the domain exceptions and their handlers, the mapping of `DataIntegrityViolationException` by constraint name, the
action checks, the visit fields for the dialog, and the dialogs' history entries in the URL state.

**Out (milestone 3):** the slot finder, reschedule and cancel, the customer messages and "Kopioi viesti", and the
Muutosloki view. The change events are written from now on; milestone 3 shows them.

**Out (milestone 4):** the hint banner, the reset button, the Playwright tests, and `state` in
`/api/demo/scenario`, which milestone 1 handed over. Nothing in milestone 2 reads `state`, and `COMPLETED` can't
be reached before reschedule exists, because visit 4 has nobody free. It is built and tested together with the
banner that reads it (see the end of this file).

## Decisions

All decisions were approved on 2026-12-01: 1–3 first, 4–12 with the changes from the plan review, and 13 came
from the review. Decision 1 was revised the same day (Base UI's toast instead of Sonner). The ones that change
the main plan's content (1, 5, 10, 12 and 13) are edited into it.

| #  | Decision | Why |
|----|----------|-----|
| 1  | Toasts with shadcn's `toast` component, built on Base UI's Toast (`@base-ui/react/toast`, already installed): `Toaster` wraps the app and `toast.add(…)` shows one. The component is in `src/components/ui/toast.tsx`. First approved as Sonner, revised on 2026-12-01. | The plan uses toasts in three places: the number of opened visits, a 500 with its `errorId`, and a failed copy (milestone 3). shadcn's Sonner component would add `sonner` and `next-themes` (the theme library removed in milestone 1), and for Base UI projects shadcn recommends `toast`. No new npm package. |
| 2  | `ScheduleRules` becomes an ordinary class with an instance method. One instance is a Spring bean, registered in `shared.ScheduleRulesConfig`; the services get it through their constructors, and the demo planners create their own. | The safety-net test replaces the rules with a stub that allows everything (`@MockitoBean`), which a static method doesn't allow. The services show in their constructors that they depend on the rules, and `scheduling` stays free of Spring. |
| 3  | Reassign returns no customer message in milestone 2: the dialog closes with a toast ("Bea on nyt tuuraaja."). Milestone 3 adds `customerMessage` and the message dialog. | The main plan puts the four message variants in milestone 3. |
| 4  | An absence flags every visit assigned to that cleaner in its range that isn't cancelled, also those where the cleaner is the tuuraaja. Each one is saved through the repository, so its version goes up. | A tuuraaja who falls ill leaves the visit open again. The version bump is what makes a dialog opened before the absence get a 409. |
| 5  | Reassign's own checks (422): `NO_SUBSTITUTE_NEEDED` when the visit is `SCHEDULED` with its regular cleaner or the target is the regular cleaner, and `ALREADY_ASSIGNED` ("Siivooja hoitaa jo tämän käynnin", a new violation code) when the target is already the visit's tuuraaja. The ranker's candidates are every cleaner except the visit's current assignee and its regular cleaner. | "Vakiosiivoojasi on estynyt" must never go to a customer whose vakiosiivooja isn't away. Putting a visit back on the regular cleaner is what reschedule does (milestone 3). The same tuuraaja again would pass every rule, because the visit is left out of that cleaner's day, and would write a change that changes nothing. The UI offers neither; the checks guard the API. |
| 6  | The ranker's score (it only orders the list): `10 × min(past visits at the customer, 4)` − `5 × km from the previous location` − `the minutes already planned that day ÷ 15`. Past visits are the cleaner's non-cancelled visits at the customer before today. Eligible first by score, ties by first name; the blocked after them by first name. The tests pin orders, not numbers, and stay clear of exact ties: history is tested against 7 km and 9 km, never exactly 8. | History is a strong bonus, capped at 40, the same as 8 km, so it never beats a trip more than 8 km shorter. The previous location is the cleaner's last visit that day ending before this one, or home. At exactly 8 km the two terms tie, and floating-point rounding would decide the test. |
| 7  | The reasons are Finnish texts from the backend: "Käynyt asiakkaalla 2 kertaa" (one visit: "Käynyt asiakkaalla kerran"; none: no history reason), "1,2 km edellisestä kohteesta" or "2,8 km kotoa", and "Ei muita käyntejä samana päivänä" / "1 muu käynti samana päivänä" / "2 muuta käyntiä samana päivänä". Each has a code (`VISITED_BEFORE`, `DISTANCE`, `DAY_LOAD`) for the tests. | One place builds the texts, and the ranker's tests check them. "Kerran" reads naturally where "1 kerran" doesn't. "Samana päivänä" instead of the sketch's "tänään", because the visit can be on another day. |
| 8  | The visit shape grows for the dialog, the same in `/api/day` and `/api/open-visits`: `version`, `date`, the regular and the assigned cleaner (`id`, `firstName`), and the customer's street address, postal code, city, key handling, notes and pets. The phone number comes with the message dialog in milestone 3. `/api/day` also gets `past`: its date is before today by the `Clock`. The visit dialog reads its visit by ID from the day board's query data, never from a copy kept in state. | The dialog opens from the board or the panel without a third endpoint, and decision 12 keeps the visit on the board behind it. A refetch (after a 409, say) then gives the dialog the current version. Only what the dialog shows is returned. With `past`, the frontend never works out "today" from the device clock (milestone 1, decision 5). |
| 9  | `POST /api/absences` answers 201 with `{ absenceId, affectedVisits: [{ id, date, startTime }] }`. | The toast needs the count, and the panel refetches anyway. |
| 10 | The change event summaries avoid inflecting names. ABSENCE_REPORTED: "Poissaolo: Aino 30.11.–1.12. Avoimiksi merkittiin 4 käyntiä.", with one visit "Avoimeksi merkittiin 1 käynti.", with none "Ei käyntejä poissaolon aikana.", and a single date for a one-day absence. VISIT_REASSIGNED: "Virtanen ma 30.11. klo 8.30: tuuraajaksi Bea.", and "Virtanen ma 30.11. klo 8.30: tuuraajaksi Dani (aiemmin Bea)." when the previous assignee was a tuuraaja. Never the absence type. Actor "Työnjohtaja (demo)". | Finnish genitives of arbitrary names ("Ainon", "Ahmedin") can't be built reliably, so the main plan's example is changed to this form. The singular and the zero case read right (an absence over a weekend flags nothing). "Aiemmin" keeps the change log complete when a tuuraaja is changed. |
| 11 | The domain exceptions live in `shared` (`NotFoundException`, `VersionConflictException`, `RuleViolationException`, `AbsenceAlreadyExistsException`), so `shared.web` handles them without depending on the feature packages. | `shared` is never part of a package cycle. The features depend on `shared`, and `shared` depends only on `scheduling` (the `ScheduleRules` bean of decision 2 and the `Violation`s that `RuleViolationException` carries), which depends on nothing but the `RestrictionType` and `PetType` enums. Feature packages may refer to each other, e.g. `absence` and `audit` through `ChangeEvent`'s typed references, as aggregates do in Spring Data JDBC. |
| 12 | Open dialogs are in the URL: `?date=…&visit=41` for a visit, `?date=…&dialog=absence` for the absence form. The URL is the only source of `date`, `visit` and `dialog`: one hook reads them from `location`, and again on every `popstate`, instead of React state that copies them. Opening a dialog pushes a history entry marked in `history.state`, and `popstate` closes it. Closing with a button calls `history.back()` if the entry has the mark, and otherwise replaces the entry without the parameter. Opening a visit from the panel first replaces `date` with the visit's date, like any date change, and then pushes `visit`. A `visit` that isn't on that day's board (after a reset) is dropped from the URL. | The main plan's back-button rule: Android back or the iOS swipe closes the sheet instead of leaving the demo. The mark survives a reload, so a reload keeps the dialog and a working Back. A dialog opened straight from a link or in a new tab has no entry of ours under it, and `history.back()` would leave the demo. Replacing the date first keeps Back from the dialog on the visit's day. |
| 13 | Aino's scenario day is tuned so its branches hold in the order a reviewer goes, and visit 1 shows a ranking: visit 1 → Bea first, Dani second; visit 2 → Dani, with Eero, the closest, blocked only by `PET_RESTRICTION`; visit 3 → Eero, with Carita, who is closer, blocked by `MAX_MINUTES_EXCEEDED`; visit 4 → nobody. A simulation of the rules found a layout for it: Dani free in the morning (visits at 12.45 and 14.45), Eero's morning visit in Herttoniemi and Eero's afternoon visit at 14.30. | In the milestone 1 layout every visit has at most one eligible cleaner, so the ranking never shows, and visits 2 and 3 both depend on Dani, who can take only one (461 of 450 minutes). A reviewer going in order would find two visits without a substitute while the script promises one. |

## Step order

The absence goes end to end first: its backend (steps 1–3), then its frontend (steps 4–5), so reporting an
absence can be tried in the browser before the ranker exists. Then the ranker, the suggestions, reassign and the
scenario (steps 6–9), and the visit dialog that uses them (step 10). Each step is one commit (a couple for the
larger ones) that you review before I go on, and after every step the relevant checks pass.

**Tracking:** tick a box when its item is done. A step is done when its **Done when** box is ticked (or, for a
step without one, all its boxes).

---

### Step 1 – `ScheduleRules` as a bean, and the action checks (TDD)

- [x] 1a, no change in behaviour: `ScheduleRules.check` becomes an instance method, `shared.ScheduleRulesConfig`
  registers the bean, and the planners and the tests use an instance (decision 2). All tests stay green.
- [x] 1b, tests first: the action checks, each returning `List<Violation>` like the hard rules. They live with the
  features they guard, as pure functions: `visit.VisitChecks` (`substitutes`, `reassign`) and
  `absence.AbsenceChecks` (`report`). `scheduling` can't use `VisitStatus`, because `visit` depends on it.
    - `DATE_IN_PAST`: a date before today in Europe/Helsinki. Today is never past, whatever the time.
    - `VISIT_CANCELLED`: the visit is cancelled.
    - `NO_SUBSTITUTE_NEEDED` and `ALREADY_ASSIGNED`: the cases of decision 5. `ALREADY_ASSIGNED` is a new
      `ViolationCode`.
    - `INVALID_ABSENCE_RANGE`: an end before the start or more than 14 days (a start in the past is
      `DATE_IN_PAST`).
- [x] **Tests:** with the `Clock` at 16:00, today's 9:00 visit is allowed and yesterday's is not; a 14-day range
  is allowed and 15 days or an end before the start is not; the regular cleaner as the target and the current
  tuuraaja as the target each get their code; each code's message is the main plan's text.

### Step 2 – Reporting an absence: `POST /api/absences`

- [x] `ReportAbsenceRequest` with the main plan's Finnish constraint messages, `@Valid`.
- [x] `AbsenceService.report`, in one transaction: cleaner exists (404) → range and date checks (422) → no
  overlapping absence (409 `ABSENCE_EXISTS`) → save the absence → flag the visits (decision 4) → one
  ABSENCE_REPORTED change event (decision 10) → log
  `absence.reported absenceId=… cleanerId=… days=… affectedVisits=…`.
- [x] Response 201 (decision 9).
- [x] The handlers this step needs (decision 17 of milestone 1): `NOT_FOUND`, `RULE_VIOLATION` with
  `violations[]` (code and message), `ABSENCE_EXISTS`, and `DataIntegrityViolationException` by constraint name
  (`ex_absence_cleaner_overlap` → `ABSENCE_EXISTS`, `ex_visit_cleaner_overlap` → `SCHEDULE_CONFLICT`, anything else
  → `DATA_CONFLICT`). The constraint name comes from `PSQLException`, so the driver moves from `runtimeOnly` to
  `implementation` and the `testImplementation` line goes away. Any other constraint is unexpected, so besides the
  generic 409 it is logged once as a WARN with only the constraint's name (the driver's message can hold the row's
  values).
- [x] **Tests** (`@SpringBootTest` + MockMvc, fixed clock):
    - a two-day absence flags the visits on both days, including one where the cleaner is the tuuraaja, and
      leaves a cancelled one alone; the versions go up; the event and the absence are written;
    - the event's summary for 4 visits, 1 visit and none (decision 10);
    - unknown cleaner → 404; missing field → 400 `VALIDATION_FAILED` with the Finnish field message; past start →
      422 `DATE_IN_PAST`; 15 days → 422 `INVALID_ABSENCE_RANGE`; overlapping absence → 409 `ABSENCE_EXISTS`;
    - the response and the event never contain the absence type, and the log line contains only IDs.

### Step 3 – The visit shape, `past` and the open visits

- [x] The visit fields of decision 8 in `DayBoardQuery` (still one query), `past` in the day board, and the
  schemas: the backend's response records, with one `VisitView` shared by both endpoints. The frontend's Zod
  schemas follow in step 4 (Zod ignores the new fields until then).
- [x] `OpenVisitsQuery`: every `NEEDS_REASSIGNMENT` visit from today on, by date and start time, in the same
  shape; `GET /api/open-visits` answers `{ visits: [...] }`, an object so a field can be added later.
- [x] **Tests:** `@DataJdbcTest` for the query (yesterday's open visit left out, today's in, the order across
  dates); the day board test extended with the new fields, and with the clock at 16:00, `past` is true for
  yesterday and false for today.

### Step 4 – Frontend: toasts, the URL state and the panel

- [x] shadcn components with `--dry-run` first, each in the step that first uses it; I'll ask before installing
  any npm package the plan doesn't list. The `toast` component is already in `src/components/ui/` (decision 1);
  its close button's label is now Finnish ("Sulje ilmoitus"). This step needed no other component.
- [x] The `Toaster` around the app; a toast for a 500 from an action, with "Virhetunnus: …". One place for every
  action: the query client's `MutationCache`. Other errors stay with the dialog that took the action.
- [x] `violations[]` (code and message) in `ProblemDetailSchema` and `ApiError`, for the 422s of steps 5 and 10.
- [x] Schemas for the new shapes (decision 8); `useOpenVisits()`.
- [x] The URL state hook of decision 12. The board's date moves into it from React state. The rules are pure
  functions in `url-state.ts` that return the history steps; `use-url-state.ts` applies them.
- [x] The Avoimet käynnit panel: a column next to the timeline on desktop, at the top on the phone, with the date,
  time, customer and pets. The column starts at 1024 px; between 768 and 1024 px the panel sits above the
  timeline, which needs the whole width there. Its rows and the "Etsi tuuraaja" button open the visit dialog
  from step 10; until then the panel only lists.
- [x] **Vitest:** the URL state of decision 12: reading, writing, dropping an invalid `visit`, `history.back()`
  only for an entry with the mark (otherwise a replace), and opening from the panel (the date replaced, then the
  visit pushed).

### Step 5 – Frontend: the absence dialog

- [x] `pnpm add react-hook-form @hookform/resolvers` (both in the plan). The shadcn components `dialog`, `field`,
  `input` and `native-select` (with `label` and `separator`) add no npm package; their English labels are now
  Finnish.
- [x] "Ilmoita poissaolo": Siivooja, Alkaen (the board's date), Päättyen (the same day), Poissaolon tyyppi, and
  "Syytä ei kysytä, eikä tyyppiä näytetä päivänäkymässä."
    - The Siivooja options come from the day board of the scenario date. It is always a weekday and usually
      already loaded. (`/api/day` lists every cleaner on any date, but the board doesn't fetch weekends.)
    - Alkaen and Päättyen are native `<input type="date">`, as on the board (milestone 1, decision 6), and the two
      selects are native too (shadcn's `native-select`), so a phone opens its own pickers. A later start takes
      the end with it.
    - A Zod schema mirrors the server's rules (the range, at most 14 days); the server's `errors[]` go next to
      their fields with `setError`, a 422/409 shows its message.
- [x] After saving: a toast with the count, in the forms of decision 10: "Poissaolo tallennettu. Avoimiksi
  merkittiin 4 käyntiä.", "Poissaolo tallennettu. Avoimeksi merkittiin 1 käynti." or "Poissaolo tallennettu.
  Siivoojalla ei ole käyntejä poissaolon aikana." The board and the panel refetch, and the dialog closes
  (decision 12).
- [x] **Vitest:** the form schema at its boundaries (the same day, 14 and 15 days, an end before the start), and
  the toast text for 4 visits, 1 and none.
- [x] **Done when:** I report an absence in the browser at 375 px and at desktop width, and its visits turn
  "Avoin" on the board and appear in the panel.

### Step 6 – The ranker (TDD, pure)

- [x] In `scheduling`: `SubstituteRanker.rank(visit, candidates, dayContext)` returning the sealed
  `CandidateEvaluation` (`Eligible(cleaner, score, reasons)` / `Blocked(cleaner, blockers)`), as in the main plan.
  The blockers are the `Violation`s of `ScheduleRules`, so their codes are the same as the 422's.
- [x] Scoring and reasons as decisions 6 and 7. The visit itself is left out of every cleaner's day.
    - The inputs are the ranker's own records: `VisitToFill` (the visit's ID, its assigned and regular cleaner,
      and the `PlannedVisit`), `Candidate` (a `CleanerSummary` and its `CleanerProfile`) and `DayContext` (per
      cleaner the day's visits with their IDs, the absences and the past visits at the customer). Step 7's
      `ScheduleQuery` builds them.
    - "Minutes already planned" are the other visits' minutes that day; the score is rounded to a whole number,
      and ties go by first name, then by ID.
- [x] **Tests:** the orders of decision 6 (4 past visits beat a trip 7 km shorter but not one 9 km shorter; a
  lighter day wins when the rest is equal), the reason texts with "kerran" and no history reason for none, the
  previous location (an earlier visit that day, otherwise home), a blocked candidate keeps every blocker in the
  fixed order, and the ranker's blocker codes equal `ScheduleRules`' codes for the same input.

### Step 7 – Suggestions: `GET /api/visits/{id}/substitutes`

- [x] `ScheduleQuery` in `visit`: the input for one visit with a fixed number of queries (the cleaners and their
  restrictions, every non-cancelled visit that day, the absences covering the day, and per cleaner their
  non-cancelled visits at this customer before today).
- [x] The endpoint: 404 for an unknown visit, 422 `NO_SUBSTITUTE_NEEDED` / `VISIT_CANCELLED` / `DATE_IN_PAST`
  when nobody may be suggested, otherwise the ranked list (eligible with reasons, blocked with the blockers'
  Finnish messages). The answer is `{ eligible: [{ cleaner, reasons }], blocked: [{ cleaner, blockers }] }`, the
  blockers in the shape of a 422's `violations[]`, and never the score. With the visit itself, a request makes
  six queries whatever the number of cleaners (checked with `bootRun` on the demo data: about 20 ms).
- [x] **Tests:** an integration test on a hand-made day (the order and a blocked candidate), and the 404 and 422
  cases.

### Step 8 – Reassign: `POST /api/visits/{id}/reassign`

- [x] `ReassignRequest {cleanerId, version}`. `VisitService.reassign`, in one transaction: visit exists (404) →
  the client's version equals the loaded one (409 `VERSION_CONFLICT`) → the action checks and `ScheduleRules` for
  the target cleaner (422 with `violations[]`) → save with `SCHEDULED` → VISIT_REASSIGNED change event
  (decision 10) → log `visit.reassigned visitId=… cleanerId=…`.
    - An unknown target cleaner is a 404 too. The action checks and the rules come back in one 422, the checks
      first, so the supervisor sees every reason at once.
    - The answer is the visit as it is now: `{ id, version, status, assignedCleaner }`. Milestone 3 adds the
      customer message.
    - The rules check and the ranker take the cleaner's day from the same `DayContext.otherVisitsOf`, which
      leaves the visit itself out.
- [x] The handlers: `VERSION_CONFLICT` (also for `OptimisticLockingFailureException`). When the exclusion
  constraint catches what the service missed, `VisitService` catches the `DataIntegrityViolationException` around
  the save, logs the WARN `schedule.conflict.db visitId=… cleanerId=…` and rethrows it, so the handler maps it to
  `SCHEDULE_CONFLICT`. The handler can't write that line, because it doesn't know the cleaner. Both read the
  constraint's name with `shared.DatabaseConstraints`.
- [x] **Tests:**
    - reassign writes the visit and its event together, and the response is the updated visit;
    - a stale version → 409, including the version seen before an absence flagged the visit;
    - a target who is absent, overlapping or has a forbidden pet → 422 with those violations;
    - the regular cleaner as the target, or a visit with its regular cleaner → 422 `NO_SUBSTITUTE_NEEDED`; the
      current tuuraaja again → 422 `ALREADY_ASSIGNED`; a cancelled visit → 422 `VISIT_CANCELLED`; a visit with a
      tuuraaja can be reassigned to another one, and its event says "(aiemmin …)";
    - the safety net: with `ScheduleRules` replaced by a stub that allows everything (`@MockitoBean`), a reassign
      onto an overlapping time returns 409 `SCHEDULE_CONFLICT` and writes the WARN line.

### Step 9 – The scenario day and `DemoScenarioTests`

- [x] Tune `ScenarioDay` for decision 13 and update its comment. `ScenarioDayTests` check the branches at the
  rule level and in order: after visit 1 goes to Bea and visit 2 to Dani, visit 3 still fits Eero, and visit 4
  fits nobody. The rules win: if no layout meets decision 13, I stop and ask.
    - Only Dani's and Eero's days changed. Dani's first visit moved from 8.00 in Lauttasaari to 12.45 in Kamppi
      (90 min), close enough to reach after visit 2. Eero's morning visit moved to Herttoniemi, and the
      afternoon one to 14.30 (90 min, so it ends by 16.00).
    - Dani could take visit 1 or 2, but not both (451 of 450 minutes), and never visit 3.
- [x] `DemoScenarioTests`, through the API and in the reviewer's order, after reporting Aino's absence on the
  scenario date:
    - visit 1: Bea first with "Käynyt asiakkaalla 2 kertaa", then Dani; reassign to Bea;
    - visit 2: Eero blocked only by `PET_RESTRICTION`, Dani first; reassign to Dani;
    - visit 3: Carita blocked by `MAX_MINUTES_EXCEEDED`, Eero first; reassign to Eero;
    - visit 4: nobody eligible.
    - It runs twice: on a Tuesday at 16.00 (the scenario date is today) and on a Saturday (it is the next
      Monday). Each run resets the demo inside its transaction, which is rolled back. It also checks Aino's
      `AT_OFFICE` visit and that every other cleaner has at least two visits, as the main plan asks, and pins
      visit 1's reasons, which show Bea's history and that Dani is farther away.
- [x] **Tests:** also, after a reset, a visit ID from before it returns 404 and never reaches a new visit.
  In `DemoScenarioTests`: a stale tab's reassign gets the 404 "Demo on ehkä nollattu", the old ID is no visit
  any more, and nothing is written.

### Step 10 – Frontend: the visit dialog and reassign

- [x] Visit blocks, list rows, and the panel's rows and "Etsi tuuraaja" become buttons (at least 44 px high on the
  phone) that open the visit dialog (decision 12).
    - A panel row is one button: "Etsi tuuraaja" only looks like a button of its own, because a button can't hold
      another and both would do the same.
- [x] A dialog on desktop, a full-height sheet on the phone: the customer and the time, the address, the key
  handling and the pets, the notes.
    - The same Base UI dialog, placed full-height below 768 px, so it closes the same way everywhere. No `sheet`
      component; `collapsible` (for the blocked list) added no npm package.
    - The dialog also says whose visit it is ("Vakiosiivooja: Aino · Tuuraaja: Bea", or the Avoin/Peruttu badge),
      because it can open from the panel, away from the cleaner's row.
- [x] Suggestions only where reassign is possible: an open visit or one with a tuuraaja, on a day that isn't
  `past` (decision 8). Only then does the dialog call `/substitutes`, so a click on any other visit never gets a
  422 (Chrome logs every 4xx in the console, and step 11 checks that it's clean). The suggestions come with their
  reasons and "Valitse", and the blocked ones are collapsed ("Ei käytettävissä (3)") with their blockers. A visit
  with nobody eligible says so; reschedule and cancel come in milestone 3.
    - The key handling shows once above the suggestions, as what it means for a tuuraaja ("Tuuraaja hakee
      vara-avaimen toimistolta."), not on every row.
    - The suggestions aren't kept after the dialog closes (`gcTime: 0`), so a dialog never shows a stale list
      first. If loading them fails, "Yritä uudelleen" refetches the board too: after a reset the visit is then
      gone from it, and the dialog closes.
- [x] Other visits show information only: a past day adds "Mennyttä päivää ei voi muuttaa.", and a visit with its
  regular cleaner shows nothing more until milestone 3 adds the move.
- [x] Reassign: the toast of decision 3, the board, the panel and the suggestions refetch.
    - The board and the panel are refetched before the dialog closes, so the visit is already on the tuuraaja's
      row; the suggestions are fetched fresh at the next opening.
- [x] Errors from the main plan: 409 → refetch and show the code's message in the dialog; 422 → the violations'
  messages; 404 → close, refetch and say the demo may have been reset; 500 → the toast with the `errorId`.
    - A 422 refetches too: the suggestions come from the same rules, so a broken rule means the screen was out of
      date. A network error or a 400 only shows its message.
    - Closing is idempotent while a Back is on its way: a 404 closes the dialog, and the refetched board then
      drops the visit too (decision 12), so a second `history.back()` could otherwise leave the demo.
- [x] **Vitest:** the error → action mapping as a plain function (which errors refetch, close or only show a
  message), and when the dialog asks for suggestions (status, tuuraaja, `past`).

### Step 11 – Redeploy and verify milestone 2

- [x] Merge to `main` → CI publishes the image → pull and `up -d` on the server.
- [x] Do the demo on a phone and in a private window, and check the console is clean.
- [x] Then the "Done when" list at the top holds.

---

## Handed over to milestone 3

- The slot finder, reschedule (also the normal move from the board) and cancel with its confirmation.
- `customerMessage` in the responses and the message dialog with "Kopioi viesti" (the reassign variant included).
- The Muutosloki view over the change events written since milestone 2.

## Handed over to milestone 4

- `state` in `GET /api/demo/scenario`: `NOT_STARTED` (no absence of Aino's covers the scenario date),
  `IN_PROGRESS` (one does, and a visit whose regular cleaner is Aino is still open on that day or later),
  `COMPLETED` (none of them is open). It goes by the regular cleaner: if Bea falls ill after taking visit 1, Liisa's
  reopened visit keeps the scenario in progress. "Or later" was added in milestone 4 (decision 1) to match the main
  plan.
- Its tests: the state goes `NOT_STARTED` → `IN_PROGRESS` → `COMPLETED` through the API (visit 3 by reschedule;
  milestone 2b swapped visits 3 and 4), and a reset brings it back to `NOT_STARTED`.

## Things to check while implementing

- [x] `@MockitoBean` on Java 25: Mockito's inline mock maker attaches itself at runtime, which newer JDKs warn
  about; if the warning shows, configure Mockito as a Java agent for the test task. It showed, so `build.gradle`
  now runs the tests with Mockito as an agent (Mockito's documented setup; the version comes from Spring Boot).
  The JVM's "Sharing is only supported for boot loader classes" notice remains: it only says that class-data
  sharing is partly off when an agent is loaded.
- [x] Each shadcn component's npm dependencies (`--dry-run`), and that Base UI's dialog closing works with the
  `popstate` handling of decision 12.
- [x] That the visit fields of decision 8 don't make `/api/day` slow on the full seed (still one query). Checked
  on 2026-12-01 with `bootRun`: one query, about 3 ms and 7 KB for the scenario day of a 757-visit seed.
- [x] If the scoring of decision 6 and the scenario's branches ever clash, the scenario layout changes, never the
  rules. Step 9 tuned only the layout; the rules and the scoring are unchanged.
- [x] Since step 5, `pnpm build` warns that the bundle is over 500 kB (530 kB, 167 kB gzipped). Look at it again in
  milestone 4, when the visit dialog exists too: load the dialogs lazily (`React.lazy`) so the board loads first,
  raise the warning limit, or leave it if the size doesn't matter for the demo. Closed in milestone 4 (decision 3):
  a limit of 600 kB, chosen from a measurement.
