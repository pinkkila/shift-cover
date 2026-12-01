# Implementation plan: Milestone 3 – Moving and cancelling, the customer messages and the change log

Status: **approved** (2026-12-01). The source of truth stays `docs/plans/main-plan.md`. This file only breaks
milestone 3 into small steps that can each be reviewed on their own. If the two ever disagree, the main plan wins and
this file is corrected.

## Goal

At the end of milestone 3, a reviewer can finish Aino's scenario and try the normal workflow on the deployed site, on
a phone too. Every change ends with the drafted customer message and a working "Kopioi viesti". Visit 3, which nobody
can take, is moved to one of Aino's free times (or cancelled). Any visit on the board can be moved to a suggested time
or to a time typed in. Muutosloki lists every change, newest first, with a link to its day.

**Done when**

- [ ] `./gradlew test` and `pnpm lint && pnpm typecheck && pnpm test && pnpm build` pass locally and in CI.
- [ ] `DemoScenarioTests` goes through the whole script through the API: visits 1, 2 and 4 to their top suggestions,
  visit 3 moved to its first suggested time, and no open visits left.
- [ ] On the deployed site, at 375 px and at desktop width:
    - Aino's scenario: each reassign ends with "Muutos tallennettu" and the reassign message, and "Kopioi viesti"
      copies it (checked by pasting). Visit 3 → a suggested time → the absence variant of the message → "Valmis"
      shows the visit on Aino's row on its new day.
    - The normal workflow: a scheduled visit on the board → a suggested time → "Käyntisi on siirretty…" → the visit
      at its new time. A time typed in that breaks a rule gets the rules' messages.
    - An open visit → "Peru käynti" → the confirmation → the cancel message → the visit faded with "Peruttu".
    - Muutosloki lists all of these, newest first; "Näytä päivä" opens the board on that day, and Back returns to
      the log.
    - Back closes the message dialog and leaves the board open, and the console is clean.

## In and out of this milestone

**In:** milestone 3 of the main plan (the slot finder, reschedule options and reschedule, which also moves any visit
from the board, cancel with its confirmation, the four message variants and "Kopioi viesti", the Muutosloki view),
and what milestones 2 and 2b handed over: `customerMessage` in the responses (the reassign variant too), the message
dialog in place of the reassign toast, the phone number for it, and the slot finder on the break rule.

**Out (milestone 4):** the hint banner and `state` in `/api/demo/scenario`, the reset button, the polish of the
loading, empty and error states, the Playwright tests, the bundle size, and the clearer empty row for a day without
regular customers. The `/problems/{slug}` pages are should item 2.

## Decisions

All decisions were approved on 2026-12-01: 1–3 before this file was written, 4–13 after its review. The ones that
change the main plan's content (1–4, 6, 7 and 9–13) are edited into it.

| #  | Decision | Why |
|----|----------|-----|
| 1  | Slots: at most two per day, the earliest valid start before 12.00 and the earliest from 12.00 on, the days in order, six in all. Each slot is an alternative, checked on its own against the cleaner's day as it is. | The main plan's "six earliest" on a 30-minute grid puts all six on one morning when the cleaner has a free day (8.00 … 10.30), so the customer gets no real choice. Two a day give a choice of days and of morning or afternoon, as in the main plan's sketch (ti 8.30, ti 12.00, ke 8.30). |
| 2  | Only an open (`NEEDS_REASSIGNMENT`) visit can be cancelled. A scheduled one is 422 `VISIT_NOT_OPEN` ("Vain avoimen käynnin voi perua"), a new violation code; a cancelled one stays `VISIT_CANCELLED` only. The dialog shows "Peru käynti" only for an open visit. | Cancel is the exception's last resort, and its message ("valitettavasti peruttu. Pahoittelemme.") fits only a cancellation by the company. A customer's own cancellation isn't modelled. As with `NO_SUBSTITUTE_NEEDED`, the UI never offers it and the check guards the API. |
| 3  | The slot search starts on the next weekday after today and runs at most 28 days (`?days=1..28`, default 28 instead of 10). It stops as soon as it has six slots. | An absence can last 14 days. With 10 days, the open visits of a long absence would get no times at all, although the vakiosiivooja is free right after it. A normal search still ends within the first few days. |
| 4  | A move to the visit's own date and start time is 422 `SAME_TIME` ("Käynti on jo tähän aikaan"), a new violation code, and the slot finder never suggests that time. | The rules leave the visit out of its own cleaner's day, so its current time looks free: a scheduled visit's own time would be suggested, and choosing it would write a change event and a "Käyntisi on siirretty" message for no change. The same reasoning as `ALREADY_ASSIGNED`. For an open visit or one with a tuuraaja, the same time is also `CLEANER_ABSENT`, because the vakiosiivooja is away that day. |
| 5  | The checks live in `VisitChecks`, like reassign's, and come in one 422 together with the rules, the checks first. **Reschedule options:** the visit isn't past or cancelled; its status is otherwise free (open, with a tuuraaja, or with its vakiosiivooja). **Reschedule:** the same, plus `DATE_IN_PAST` for a new date before today (reported once, even if the visit's own date is past too) and `SAME_TIME`, then `ScheduleRules` for the vakiosiivooja on the new date, with the visit left out of that day. **Cancel:** not past, `VISIT_CANCELLED`, `VISIT_NOT_OPEN`. | The main plan's actions: a move always puts the visit back on its vakiosiivooja, so the rules are checked for them. The supervisor sees every reason at once, as with reassign. |
| 6  | `visit.CustomerMessages` (pure) builds the four variants exactly as the main plan words them. `{pvm}` is "ma 30.11." and `{aika}` "8.30". A move gets its variant from the visit's status before the move: an open visit gets the absence variant, any scheduled one (also with a tuuraaja) the customer-request variant. The date and time formats move from `ChangeSummaries` to `shared.FinnishFormats`, which both use. | One place for the texts, tested word for word. The change log and the message can never format a date differently. |
| 7  | Reassign, reschedule and cancel answer with one shape: the visit as it is now (`id`, `version`, `date`, `startTime`, `status`, `assignedCleaner`) and `customerMessage: { firstName, phone, text }`. The phone number is only in these answers, never in `/api/day`. | The message dialog needs the recipient's first name and phone ("Viesti asiakkaalle: Liisa, 040 000 0123"). The board never shows a phone number, so it doesn't carry one (data minimization). One shape means one Zod schema and one dialog. |
| 8  | The change summaries, never inflecting names: VISIT_RESCHEDULED "Virtanen ma 30.11. klo 12.45: siirretty ti 1.12. klo 8.00." and VISIT_CANCELLED "Virtanen ma 30.11. klo 12.45: peruttu." The log lines: `visit.rescheduled visitId=… cleanerId=…` and `visit.cancelled visitId=…`. | The same form as milestone 2's reassign summary. The board shows who has the visit now. |
| 9  | `GET /api/events` answers `{ events: [{ id, createdDate, createdTime, summary, boardDate }] }`, newest first, at most the 100 newest. `createdDate` and `createdTime` are Helsinki wall-clock values ("2026-12-01", "16:03"), converted on the server with the `Clock`'s zone. `boardDate` is the day "Näytä päivä" opens: the visit's current date, or the absence's start date. One SQL query in `audit.ChangeLogQuery`, and no migration. | The frontend never parses an instant (CLAUDE.md) and formats these like every other date. A change event stores no date of its own: taking it from the visit needs no migration, and after a later move the link opens the day where the visit is now. The demo resets every night, so a day's log rarely reaches 100; when it does, the view says "Näytetään 100 uusinta muutosta." |
| 10 | The message dialog ("Muutos tallennettu") follows every reassign, reschedule and cancel, in place of milestone 2's reassign toast. It is in the URL as `dialog=message`, but the message itself is kept only in memory, never in the URL or in `history.state`. After a reload there is no message, so the parameter is dropped, like an unknown visit. | The main plan's back-button rule covers it: Back closes it and stays in the demo. Drafted messages aren't stored (main plan), and the URL or the browser history would keep a customer's name and phone number after the dialog closed. |
| 11 | The history steps after a change are pure functions in `url-state.ts`, and they run before the board is refetched. On the same day (a reassign, a cancel or a move within the day), the message replaces the visit's entry and keeps its mark, so "Valmis" and Back return to the board. After a move to another day, the visit's entry is replaced by the board on the new day, and the message is pushed on top of it. "Valmis" then shows the visit at its new time, and Back from there returns to the day it came from. | The visit dialog closes itself when its visit isn't on the board (decision 12 of milestone 2). If the refetched board, without the moved visit, arrived while the URL still had `visit=`, the dialog would close and go back under the message. Showing the new day is the confirmation the supervisor needs, and what milestone 4's E2E test checks ("it shows at the new time"). |
| 12 | The visit dialog's sections on a day that isn't past: "Tuuraajat" (an open visit or one with a tuuraaja, as now), then "Siirrä toiseen aikaan" (any visit that isn't cancelled), then "Peru käynti" (an open visit only). **The move section** has the suggested times as buttons ("ti 1.12. 8.00") and a time of the supervisor's own: native date and time inputs and "Siirrä", with react-hook-form and a Zod schema (both fields required; the server checks the date against today and the rules). For an open visit or one with a tuuraaja, one line says "Uuteen aikaan käynnin hoitaa vakiosiivooja Aino." **"Peru käynti"** is a quiet text button that turns its section into the confirmation in place: "Perutaanko käynti? Peruttua käyntiä ei voi palauttaa." with "Peru käynti" (destructive) and "Takaisin". A cancelled visit's dialog says "Peruttua käyntiä ei voi muuttaa." | The main plan's sketch, in its order. A move always returns the visit to the vakiosiivooja, and the line says so without inflecting the name. A confirmation in place needs no second dialog on top of the sheet: no extra history entry and nothing new from shadcn. The suggested times are fetched like the suggestions: only when the section shows, never kept after the dialog closes (`gcTime: 0`), and refetched with the board after a 409 or 422. |
| 13 | Päivänäkymä and Muutosloki are two links in the header, with `aria-current` on the active one, not a tabs component. Muutosloki is `?view=log`, opened with `pushState`, and the board's date stays in the URL meanwhile. "Näytä päivä" pushes the board on that date, so Back returns to the log. Each entry shows its time ("ti 1.12. klo 16.03"), the summary and "Näytä päivä". | The main plan's URL rules: switching the view pushes. Switching views is navigation, so links fit it better than a tab widget, and they need no new component. |

## Step order

Each action goes end to end before the next, so it can be tried in the browser before the next one starts. The
customer messages come first, because every action ends with one: the reassign that already exists gets its message
and the message dialog (steps 1–2). Then the move, which is both the normal workflow and the no-substitute path (steps
3–6), the cancel (steps 7–8) and the change log (steps 9–10). Each step is one commit that you review before I go on,
and after every step the relevant checks pass.

**Tracking:** tick a box when its item is done. A step is done when its **Done when** box is ticked (or, for a step
without one, all its boxes).

---

### Step 1 – The customer messages (TDD), and reassign returns its message

- [x] `shared.FinnishFormats`: "ma 30.11.", "30.11." and "8.30", moved out of `ChangeSummaries`, which now uses it. No
  change in behaviour, and its tests stay as they are.
- [x] Tests first: `visit.CustomerMessages` (decision 6).
    - Each of the four variants word for word, and the move variant chosen by the visit's status before the move.
    - None of the texts contains an `AbsenceType` name or its Finnish label (Sairauspoissaolo, Tilapäinen
      hoitovapaa, Loma, Muu poissaolo).
- [x] `VisitChangeResponse` (decision 7) replaces `ReassignResponse`, and reassign fills `customerMessage` with the
  reassign variant. The customer's first name and phone come with the customer the service already loads.
- [x] **Tests:** `ReassignApiTests` checks the message, the first name and the phone in the answer.

### Step 2 – Frontend: the message dialog and "Kopioi viesti"

- [x] The schema for the change answer (decision 7); `useReassign` resolves with it.
- [x] The history steps of decisions 10 and 11 in `url-state.ts` (`dialog=message`), and the message kept in memory
  next to the URL state.
- [x] The message dialog, a full-height sheet on the phone like the visit dialog:
    - "Muutos tallennettu" and "Viesti asiakkaalle: Liisa, 040 000 0123";
    - the text as plain, selectable text (`whitespace-pre-line`);
    - "Kopioi viesti" and "Valmis" (the primary button);
    - the muted line "Lähetys hoidettaisiin erillisellä viestipalvelulla, jota tässä demossa ei ole."
- [x] "Kopioi viesti" uses `navigator.clipboard.writeText`. On success the button says "Kopioitu" for two seconds;
  on failure a toast says "Kopiointi ei onnistunut. Valitse teksti ja kopioi se itse."
- [x] Reassign opens the message dialog instead of the toast (milestone 2's decision 3 ends here).
- [x] **Vitest:** the history steps. On the same day the message replaces the visit's entry and keeps its mark; on a
  new day the entry is replaced by the board and the message pushed; after a reload, `dialog=message` without a
  message is dropped; closing goes back only from a marked entry.
- [x] **Done when:** in the browser at 375 px and at desktop width, choosing a tuuraaja shows the message, "Kopioi
  viesti" copies it, and both Back and "Valmis" leave the board open.

### Step 3 – The move and cancel checks (TDD)

- [x] `ViolationCode`: `VISIT_NOT_OPEN` and `SAME_TIME` with their messages (decisions 2 and 4), among the action
  checks, so the order of a 422 stays fixed.
- [x] Tests first: `VisitChecks.rescheduleOptions`, `reschedule` and `cancel` (decision 5).
    - With the `Clock` at 16:00, today's visit can be moved and cancelled, and yesterday's can't.
    - A new date of today is allowed; yesterday is `DATE_IN_PAST`, reported once even when the visit is past too.
    - The same date and start is `SAME_TIME`; the same start on another day isn't.
    - A scheduled visit, with its vakiosiivooja or with a tuuraaja, can't be cancelled (`VISIT_NOT_OPEN`); a
      cancelled one gets only `VISIT_CANCELLED`.

### Step 4 – The slot finder (TDD, pure)

- [x] In `scheduling`: `SlotFinder.find(visit, regularCleaner, calendar, fromDate, days)` returns the slots in time
  order.
    - `calendar` holds the vakiosiivooja's non-cancelled visits by date, with their IDs, and their absences. The
      finder leaves the visit itself out of its day, as `DayContext` does for the ranker.
    - `fromDate` is the next weekday after today (`SlotFinder.firstDay(today)`).
    - Every candidate goes through `ScheduleRules`, so travel, the break, absences, working days and hours and the
      daily maximum all count.
- [x] The candidates: a 30-minute grid from the first full or half hour at or after `workStart`, ending by `workEnd`.
  Per day, the earliest valid start before 12.00 and the earliest from 12.00 on (decision 1). Never the visit's own
  date and start (decision 4). The search stops at six.
- [x] **Tests:**
    - never today, a weekend or an absence day; with the `Clock` on a Saturday and Aino absent on Monday, no Monday
      slot;
    - a free day gives 8.00 and 12.00; a busy morning pushes the morning slot past the visit, its travel and the
      break, or leaves the day with only an afternoon slot;
    - the search stops at six, and `days` limits it;
    - a 14-day absence still gets slots after it within 28 days;
    - the visit's own start is never suggested, but the same start on another day is.

### Step 5 – Moving a visit: reschedule options and reschedule

- [x] `ScheduleQuery`: the input for one cleaner over a date range, with a fixed number of queries whatever the number
  of days: the visit's customer, the vakiosiivooja, their non-cancelled visits in the range with their locations, and
  their absences overlapping it. The move uses it for the one new date.
- [x] `GET /api/visits/{id}/reschedule-options?days=1..28` (default 28): 404, 422 (decision 5) or
  `{ slots: [{ date, startTime }] }`. A `days` outside 1–28 is a 400 through method validation.
- [x] `RescheduleRequest {date, startTime, version}` with the main plan's Finnish messages. `VisitService.reschedule`,
  in one transaction:
    - visit exists (404) → the client's version (409) → the checks and the rules (one 422);
    - save on the vakiosiivooja as `SCHEDULED`, with the exclusion constraint's WARN and 409 as in reassign;
    - the VISIT_RESCHEDULED change event (decision 8) and the log line;
    - the answer with the move's message variant.
- [x] `DemoScenarioTests`: after visits 1, 2 and 4, visit 3 gets slots, none of them on the scenario date, and is
  moved to the first one; then no open visits are left. In the Saturday run, no slot falls on the Monday, when Aino is
  absent.
- [x] **Tests** (`@SpringBootTest` + MockMvc on a hand-made day):
    - moving a scheduled visit writes the visit and its event together, and the answer has the customer-request
      message;
    - moving an open visit puts it back on its vakiosiivooja as `SCHEDULED`, with the absence variant; a visit with
      a tuuraaja goes back to its vakiosiivooja too;
    - a stale version → 409, including the version seen before an absence flagged the visit (main plan);
    - a new date of yesterday → `DATE_IN_PAST`; the same time → `SAME_TIME`; a Saturday → `OUTSIDE_WORKING_HOURS`;
      the vakiosiivooja absent or busy then → `CLEANER_ABSENT` or `OVERLAP`, all in one 422 with the checks first;
    - a cancelled or past visit → 422 for both the options and the move; an unknown visit → 404; a missing field →
      400 with its Finnish message; `days=0` and `days=29` → 400;
    - the safety net, next to reassign's: with `ScheduleRules` stubbed (`@MockitoBean`), a move onto an overlapping
      time → 409 `SCHEDULE_CONFLICT`.

### Step 6 – Frontend: moving a visit

- [x] Schemas and hooks: `useRescheduleOptions(visitId)` (`gcTime: 0`) and `useReschedule()`.
- [x] The move section of decision 12: the suggested times as buttons, the form for a time of one's own, and the
  vakiosiivooja line. Without suggestions it says "Ei vapaita aikoja seuraavan neljän viikon aikana." Any visit that
  isn't past or cancelled can be moved, which makes this the normal workflow too.
- [x] A move ends in the message dialog. After a move to another day, "Valmis" shows that day (decision 11).
- [x] Errors as for reassign (milestone 2's mapping): a 409 or 422 refetches the board, the panel, the suggestions
  and the times; a 400's field errors go next to the date and the time.
- [x] **Vitest:** which sections the dialog shows (by status, tuuraaja and `past`), the form schema, and the time
  buttons' labels.
- [ ] **Done when:** in the browser at both widths, the scenario's visit 3 moves to a suggested time, and a scheduled
  visit moves both to a suggested time and to one typed in.

### Step 7 – Cancelling an open visit

- [ ] `CancelVisitRequest {version}`. `VisitService.cancel`, in one transaction: 404 → 409 → the checks (422) →
  `CANCELLED`, the assigned cleaner unchanged → the VISIT_CANCELLED change event and the log line → the answer with
  the cancel message.
- [ ] **Tests:**
    - cancelling an open visit writes the visit and its event together, and the answer has the cancel message;
    - a scheduled visit → 422 `VISIT_NOT_OPEN`; cancelling again → 422 `VISIT_CANCELLED`;
    - a cancelled visit can't be reassigned or moved (422 `VISIT_CANCELLED`);
    - a stale version → 409.

### Step 8 – Frontend: the cancel and its confirmation

- [ ] "Peru käynti" for an open visit, the confirmation in place (decision 12), then the message dialog. Errors as
  for the other actions.
- [ ] **Done when:** in the browser at both widths, an open visit is cancelled after the confirmation, its message
  shows, and the visit is faded with "Peruttu" on the board and gone from the panel.

### Step 9 – The change log: `GET /api/events`

- [ ] `audit.ChangeLogQuery`: one SQL query, newest first (by `created_at`, then `id`), at most 100, with the board
  date of decision 9. The times are converted to Helsinki wall-clock values in Java, with the `Clock`'s zone.
- [ ] **Tests** (`@DataJdbcTest` + Testcontainers, like the day board's query):
    - the order, and only the 100 newest;
    - the board date from the visit (its current date after a move) and from the absence;
    - a `created_at` of 22.30 UTC on a winter evening is 00.30 the next day in Helsinki.

### Step 10 – Frontend: Muutosloki

- [ ] The two header links and `view=log` in the URL state (decision 13).
- [ ] The log view with its loading, error and empty ("Ei vielä muutoksia.") states, and "Näytetään 100 uusinta
  muutosta." when the list is full.
- [ ] Every action, and reporting an absence, also invalidates the log's query, so it is current when it opens.
- [ ] **Vitest:** the view in the URL. Switching pushes; "Näytä päivä" pushes the board on its date without `view`;
  an unknown `view` falls back to the board.
- [ ] **Done when:** in the browser, the log shows the scenario's changes newest first, "Näytä päivä" opens the right
  day, and Back returns to the log.

### Step 11 – Redeploy and verify milestone 3

- [ ] Merge to `main` → CI publishes the image → pull and `up -d` on the server.
- [ ] Do the scenario and the normal workflow on a phone and in a private window. Check that "Kopioi viesti" works
  under the CSP, and that the console is clean.
- [ ] Then the "Done when" list at the top holds.

---

## Handed over to milestone 4

- `state` in `/api/demo/scenario` and its tests (milestone 2's handover): `COMPLETED` can now be reached, with visit
  3 moved or cancelled.
- The E2E tests use this milestone's message dialog ("Valmis" after a reassign) and its move from the board to a
  suggested time, which then shows at the new time (decision 11).

## Things to check while implementing

- [ ] `navigator.clipboard.writeText` on the deployed HTTPS site, under the CSP, on a phone and on desktop.
- [x] The switch from the visit dialog to the message dialog with Base UI: where the focus goes, and that the
  `popstate` handling still holds while one closes and the other opens.
- [ ] Decision 11's steps for a move to another day, with Base UI's close animation and with Back on iOS and Android.
- [x] That the reschedule options take a fixed number of queries, and how long they take on the full seed with
  `bootRun`. Checked on 2026-12-01 for Aino's visit 3 on a 531-visit seed: five queries (the visit, then the
  customer, the vakiosiivooja, their visits and their absences), about 8 ms. The six times reached 14.12., because
  several of Aino's days had room only in the morning or not at all: a 10-day search would have found five.
