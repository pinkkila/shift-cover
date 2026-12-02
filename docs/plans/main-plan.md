# Main Plan: "Siivooja sairastui" – morning sick-call reassignment

## Problem

The promise of recurring home cleaning is the *vakiosiivooja*: the same cleaner at every recurring visit. When a
cleaner calls in sick at 7:00, the supervisor (työnjohtaja) has little time to handle the day's visits, and a
longer sick leave or a holiday (loma) affects several days. For each visit they have to find a substitute who is
free, close enough, has no conflicts (pets vs work restrictions, working-hour limits) and ideally has been to that
customer before. If nobody fits, the visit has to be moved (or, as a last resort, cancelled), and every customer
has to be told. This demo turns that scramble into a guided ~2-minute workflow that also works on a phone.

- **Normal workflow:** a day board of cleaners and their visits. When a customer asks for another time, the
  supervisor moves the visit (siirrä käynti): the system suggests free slots for the regular cleaner, checks
  conflicts, drafts a message for the customer and writes a change log entry.
- **Exception:** report an absence for one or more days, and the system flags the cleaner's visits, ranks
  substitutes with reasons, lets the supervisor reassign, reschedule or (as a last resort) cancel, drafts a
  message for each customer and writes a change log.

Moving a visit in the normal workflow and rescheduling one in the exception are the same operation (same
endpoint, same rules), so the normal workflow costs almost nothing extra.

## Scope

**Must (the demo is incomplete without these)**

- Day board (päivänäkymä): cleaners as rows, visits as blocks on a timeline, plus a date picker. Below 768 px the
  board is a list per cleaner (see Screens).
- Move a visit (siirrä käynti), the normal workflow: click a visit, pick a suggested free slot or enter a date
  and time. Conflict checks, a drafted customer message and a change log entry. Same endpoint as reschedule.
- Report absence (ilmoita poissaolo): cleaner + start and end date (default one day, at most 14 days) + absence
  type. The cleaner's visits in that range become `NEEDS_REASSIGNMENT`.
- "Avoimet käynnit" panel: every open visit from today on, sorted by date and start time, with ranked substitute
  suggestions and the reasons for each.
- Reassign to the chosen substitute. The server checks the rules again before saving. A chosen tuuraaja can be
  changed later the same way.
- No-substitute path: reschedule (siirrä toiseen ajankohtaan) with suggested free slots, or, as a last resort
  for an open visit, cancel (peru käynti) after a confirmation step.
- Customer message drafted after every change, with a working "Kopioi viesti" button. Nothing is stored or sent (see
  Customer messages).
- Tuuraaja badge on visits whose assigned cleaner isn't the regular one. The contract keeps the vakiosiivooja.
- Change log (muutosloki).
- Demo reset button (with a confirmation), a nightly automatic reset and a state-aware "Kokeile näin" hint with an
  "Aloita esimerkki" button (see Seed data).
- ProblemDetail errors built from `ProblemType`, logging with a request ID, and validation in three layers (see
  the sections below).
- No double booking: a Postgres exclusion constraint makes overlapping visits for the same cleaner impossible,
  even when two supervisors act at the same moment (see Validation, layer 3).
- Optimistic locking: if two supervisors act at once, show a 409 "Tilanne muuttui, ehdotukset päivitettiin" message.
- Playwright E2E tests for the two main flows, run locally at desktop and phone width.
- Deployed HTTPS link and a `docker compose up` local start.

**Should (build in this order; if time runs short, cut from the bottom up)**

1. Prod logs as Spring Boot structured JSON (ECS). One property; the must version is plain text with the request
   ID in every line.
2. `/problems/{slug}` documentation pages for the error types (see Error handling).
3. Log-capture test: a reassign never writes a customer name to the log.
4. Concurrency test (`@RepeatedTest`) for double booking. The deterministic stub test (must) already proves the
   safety net; this one shows it under a real race.
5. Playwright E2E in CI against compose.

Nothing from the must list is cut to make room for these. The visible demo (phone layout, the scenario, the
messages) always comes first.

**Explicitly out of scope (the README says so)**

- Authentication and roles, rate limiting, real maps/routing APIs, payroll.
- Editing contracts or recurrence rules, including changing a contract's vakiosiivooja. That is also how an
  absence longer than 14 days would be handled.
- Creating visits by hand (one-off visits): every visit comes from a contract.
- Withdrawing or shortening a reported absence. In the demo, Nollaa demo starts over.
- Actually sending messages to customers or employees. The demo drafts the customer message and the supervisor
  copies it (see Customer messages).
- Työparit (two cleaners sharing a visit): one cleaner per visit.
- Key pick-up logistics: cleaners are assumed to collect the keys they need at the start of the working day.

## Screens

The texts in the sketches are indicative. The final Finnish wording lives in the components.

**Principles**

- **Phone first for the exception.** The sick call comes early in the morning, often before the supervisor is at
  a desk, so every step from reporting the absence to copying the last message works at 375 px.
- **Most urgent first.** Open visits are sorted by date and start time.
- **Every suggestion says why, and every change ends with the message for the customer.**
- **Labels, not colour alone.** "Avoin", "Tuuraaja", "Peruttu" and "Poissa" are text badges; colour only repeats
  them.

**Desktop (768 px and wider)**

```
Työnjohto (demo)            [Päivänäkymä] [Muutosloki]                  [Nollaa demo]
+-------------------------------------------------------------------------------------+
| Kokeile näin: Ilmoita Ainon sairauspoissaolo päivälle ma 30.11. ja katso, miten     |
| hänen käyntinsä jaetaan.                                        [Aloita esimerkki]  |
| Kokeile myös: avaa mikä tahansa käynti ja siirrä se toiseen aikaan.                 |
+-------------------------------------------------------------------------------------+
 <  ma 30.11.2026  >                                               [Ilmoita poissaolo]
+--------------+------------------------------------------+---------------------------+
|              | 8     9     10    11    12    13    14   | Avoimet käynnit (4)       |
| Aino  Poissa | [Avoin  Virtanen ][Avoin  Laine ]  [Av.. | ma 30.11.                 |
| Bea          |     [Mäki       ]     [Salo         ]    |  8.30 Liisa Virtanen      |
| Carita       | [Koski     ]   [Tuuraaja  Lehto ]        |  Esimerkkikuja 4 · Koira  |
| ...          |                                          |  [Etsi tuuraaja]          |
+--------------+------------------------------------------+---------------------------+
```

- The timeline is a CSS grid from 8:00 to 17:00, the working hours, outside which no visit can be. No
  drag-and-drop: clicking a visit opens the visit dialog.
- Cancelled visits stay visible, faded and labelled "Peruttu", so the board matches the change log.

**Phone (narrower than 768 px)**

```
Työnjohto (demo)   [Nollaa demo]
[Päivänäkymä] [Muutosloki]
+-------------------------------+
| Kokeile näin: ...             |
| [Aloita esimerkki]            |
+-------------------------------+
<  ma 30.11.  >
[Ilmoita poissaolo]
Avoimet käynnit (4)
+-------------------------------+
| ma 30.11. 8.30–10.30          |
| Liisa Virtanen · Koira        |
| [Etsi tuuraaja]               |
+-------------------------------+
Aino · Poissa
  8.30–10.30  Virtanen    Avoin
Bea
  9.00–11.30  Mäki
  12.30–15.00 Salo
```

- The open visits come first, then one compact list per cleaner. Touch targets are at least 44 px high.
- **The back button stays in the demo.** Without a router, Android back or the iOS swipe on an open sheet would
  leave the site. So the History API (no library) keeps the state in the URL:
    - `?date=YYYY-MM-DD`, plus `view=log` for Muutosloki. A reload keeps the day, and a missing or invalid `date`
      falls back to the default day (parsed by hand, never with `new Date(string)`).
    - Switching the view uses `history.pushState`. Changing the date uses `replaceState`, so back doesn't step
      through every day.
    - Opening a dialog or sheet pushes a history entry, and `popstate` closes it. Closing with a button calls
      `history.back()`, so no stale entry is left.
    - The dialogs in the URL: `visit=41`, `dialog=absence`, `dialog=example` (the absence dialog filled in by
      "Aloita esimerkki"), `dialog=message` and `dialog=reset` (the "Nollaa demo" confirmation). They belong to the
      board, so Muutosloki drops them, except `dialog=reset`: "Nollaa demo" is in the header on both views.
    - After a change, the message dialog (`dialog=message`) replaces the visit sheet's entry. After a move to
      another day, the sheet's entry is replaced by the board on the new day instead, and the message dialog is
      pushed on top of it, so "Valmis" shows the visit at its new time. These steps run before the board is
      refetched: a visit sheet whose visit is missing from the board (e.g. after a reset) closes itself, and it
      mustn't do that under the message.
    - The message itself is kept only in memory, never in the URL or `history.state`, because drafted messages
      aren't stored. After a reload there is no message, and `dialog=message` is dropped.
    - A dialog opened straight from a URL (a shared link or a new tab) has no entry of ours under it, and
      `history.back()` would leave the demo. So the entries we push carry a mark in `history.state` (it survives
      a reload), and without the mark, closing replaces the entry instead.

**Visit dialog** (a full-height sheet on the phone)

```
Liisa Virtanen · ma 30.11. klo 8.30–10.30 (2 h)
Esimerkkikuja 4, 00560 Helsinki · Avain toimistolla · Koira
Huom: Imuri eteisen kaapissa.

Tuuraajat                                      (open and Tuuraaja visits)
 1. Bea     Käynyt asiakkaalla 4 kertaa · 1,2 km edellisestä kohteesta    [Valitse]
 2. Dani    3,8 km edellisestä kohteesta · 1 muu käynti tänään           [Valitse]
 > Ei käytettävissä (3): Eero – Ei koirakohteita · Fanni – Poissa · ...

> Siirrä toiseen aikaan             (one collapsed row under Tuuraajat; open on its own otherwise)
 [ti 1.12. 8.30] [ti 1.12. 12.00] [ke 2.12. 8.30]    tai  [pvm] [klo] [Siirrä]

Peru käynti
```

- The sections, on a day that isn't past: Tuuraajat for an open visit or one with a tuuraaja, Siirrä toiseen
  aikaan for any visit that isn't cancelled, and Peru käynti for an open visit only.
- When the dialog has Tuuraajat, they lead: the visit's details sit in a muted box, the suggestions in a framed list,
  and only the top suggestion's "Valitse" is a primary button. Siirrä toiseen aikaan is then one collapsed row, one
  tap away, and it opens by itself when nobody can substitute. Without Tuuraajat it is open, since moving is then
  the visit's action.
- Substitutes are shown as reasons, never as a numeric score. Blocked candidates are collapsed but one tap away.
- The suggested times are buttons; a time of one's own uses native date and time inputs. A move always puts the
  visit back on its vakiosiivooja, and the suggested times are the vakiosiivooja's free times, so for every visit one
  line says so, without inflecting the name: "Uuden ajan käynnin hoitaa vakiosiivooja Aino."
- "Peru käynti" is a quiet text button. It turns its section into a confirmation in place, with no second dialog on
  top of the sheet: "Perutaanko käynti? Peruttua käyntiä ei voi palauttaa." with "Peru käynti" (destructive) and
  "Takaisin".
- On a past date the dialog only shows information: "Mennyttä päivää ei voi muuttaa." The board says the same next
  to the date, so a past day doesn't look editable. A cancelled visit's dialog says "Peruttua käyntiä ei voi
  muuttaa."

**Absence dialog:** Siivooja, Alkaen (defaults to the board's date), Päättyen (defaults to the same day),
Poissaolon tyyppi (Sairauspoissaolo, Tilapäinen hoitovapaa, Loma, Muu poissaolo) and a short line: "Syytä ei
kysytä, eikä tyyppiä näytetä päivänäkymässä." "Aloita esimerkki" first moves the board to the scenario date and
then opens this dialog (`dialog=example`) filled in for Aino, the scenario date and Sairauspoissaolo; the supervisor
still saves it. Because it is in the URL, Back closes it and a reload keeps it filled in. After saving, a toast says
how many visits are open, and the Avoimet käynnit panel updates.

**Message dialog** (after every reassign, reschedule and cancel)

```
Muutos tallennettu
Viesti asiakkaalle: Liisa, 040 000 0123
+------------------------------------------------------------------+
| Hei Liisa! Vakiosiivoojasi on estynyt ma 30.11. Käyntisi klo 8.30 |
| hoitaa tuuraajana Bea.                                            |
+------------------------------------------------------------------+
[Kopioi viesti]                                             [Valmis]
Lähetys hoidettaisiin erillisellä viestipalvelulla, jota tässä demossa ei ole.
```

**Muutosloki:** newest first, at most the 100 newest (when the list is full, the view says "Näytetään 100 uusinta
muutosta."). Each entry has its time ("ti 1.12. klo 16.03"), the summary and a "Näytä päivä" link that opens the
board on its day: the visit's current date, or the absence's start date. Back from there returns to the log.

**Reset confirmation:** "Nollaa demo" in the header, on both views, opens an alert dialog (`dialog=reset`):
"Nollataanko demo?", "Kaikki muutokset poistuvat kaikilta kokeilijoilta.", "Nollaa demo" (destructive) and
"Peruuta". After the reset everything on the screen is fetched again, because a reset changes every ID, and a toast
says "Demo nollattiin." The view and the date stay as they were.

**States:** skeletons while loading; "Ei käyntejä tälle päivälle." for an empty day; "Ei sovittuja käyntejä." on a
cleaner's row without visits; "Viikonloppuna ei ole käyntejä." on weekends; an error box with the message for the
ProblemDetail `code` and "Yritä uudelleen"; for 500 errors the `errorId` ("Virhetunnus: 3f2a…").

## Domain model (aggregates)

Spring Data JDBC is built around aggregates (DDD style). One repository per aggregate root, child entities saved
and loaded together with their root, and references **between** aggregates by ID only.

| Aggregate root | Children (own tables)                        | References by ID                                                    | Key fields                                                                                                             |
|----------------|----------------------------------------------|---------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------|
| `Cleaner`      | `CleanerRestriction` (`cleaner_restriction`) | –                                                                   | first and last name, home lat/lon, work start/end, `maxMinutesPerDay` (visit + travel minutes, see Substitute ranking) |
| `Customer`     | `CustomerPet` (`customer_pet`)               | –                                                                   | first and last name, fictional address, fake phone number, lat/lon, key handling type, notes                           |
| `Contract`     | –                                            | customer, regular cleaner                                           | frequency (WEEKLY/BIWEEKLY), `firstVisitDate`, start time, duration                                                    |
| `Visit`        | –                                            | contract, customer, assigned cleaner, regular cleaner               | `visitDate`, `startTime`, `durationMinutes`, status, `@Version version`                                                |
| `Absence`      | –                                            | cleaner                                                             | `startDate`, `endDate` (inclusive), `type` (`AbsenceType`), createdAt                                                  |
| `ChangeEvent`  | –                                            | visit (optional), absence (optional); at least one is set (`CHECK`) | type, actor ("Työnjohtaja (demo)"), summary, createdAt                                                                 |

- `AbsenceType`: `SICK_LEAVE` (Sairauspoissaolo), `CHILD_CARE_LEAVE` (Tilapäinen hoitovapaa), `VACATION` (Loma),
  `OTHER` (Muu poissaolo). No free-text reason (see Data protection).
- `CleanerRestriction`: `NO_DOGS` (Ei koirakohteita), `NO_CATS` (Ei kissakohteita).
- `CustomerPet`: `DOG`, `CAT`.
- Contract frequency: `WEEKLY` (Joka viikko), `BIWEEKLY` (Joka toinen viikko). `firstVisitDate` sets the weekday
  and, for `BIWEEKLY`, which weeks the visits fall on.
- Working hours (`workStart`–`workEnd`) apply Monday to Friday. Weekends are not working days.
- Visits are rows created from contracts. In the demo, the generator creates them for six weeks back and four
  weeks ahead (see Seed data); a real system would add them with a rolling job. Past visits are the visit
  history the ranker uses.
- Key handling type. Only the type is stored, never a key box or door code. It is information for the
  supervisor, shown on the visit and with each substitute suggestion. It is not a scheduling rule and adds no
  travel time: cleaners are assumed to collect the keys they need at the start of the working day.
    - `AT_OFFICE` (Avain toimistolla): the regular cleaner carries their own key, and the office keeps a spare
      for a substitute.
    - `CUSTOMER_HOME` (Asiakas kotona): the customer opens the door.
    - `KEY_BOX` (Avainboksi): any cleaner can get in. The code is given outside the system.

Visit status: `SCHEDULED`, `NEEDS_REASSIGNMENT`, `CANCELLED`. There are three actions on a visit:

- **Reassign** changes the assigned cleaner, and the status becomes `SCHEDULED`. It is allowed for an open
  (`NEEDS_REASSIGNMENT`) visit and for a visit that already has a tuuraaja (the assigned cleaner isn't the regular
  one), so a chosen tuuraaja can be changed later. When the regular cleaner is assigned, it is 422
  `NO_SUBSTITUTE_NEEDED`: the "Vakiosiivoojasi on estynyt" message must never go to a customer whose vakiosiivooja
  isn't away. The substitutes endpoint answers the same way. The ranker leaves the visit itself out of every
  cleaner's day, and the current tuuraaja isn't offered again: choosing them again is 422 `ALREADY_ASSIGNED`,
  because it would change nothing.
- **Reschedule** (also the normal "siirrä käynti") changes the date/time and puts the visit back on the regular
  cleaner, and the status becomes `SCHEDULED`. A move to the visit's own date and start time is 422 `SAME_TIME`,
  because it would change nothing, and the slot finder never suggests that time.
- **Cancel** (the last resort) sets `CANCELLED`. Only an open (`NEEDS_REASSIGNMENT`) visit can be cancelled; any
  other is 422 `VISIT_NOT_OPEN`, because the cancel message ("valitettavasti peruttu") fits only a cancellation by
  the company. A cancelled visit no longer blocks the cleaner's time, and it can't be reassigned, rescheduled or
  cancelled again (422 `VISIT_CANCELLED`).

The history is in `ChangeEvent`, not in extra status values.

The visit change and its change event are written **in the same transaction**, so the change log never shows a
change that didn't happen and never misses one that did. The same goes for an absence: the absence, the flagged
visits and their change event are one transaction.

## Persistence with Spring Data JDBC

**Why JDBC instead of JPA (ADR 0001):** explicit SQL and no lazy loading, dirty checking or session surprises.
Aggregate boundaries match the domain, the schema is fully owned by Flyway, and the read side can use plain,
readable SQL.

**Write side (repositories):**

- Aggregates as Java **records** (immutable), e.g.
  `record Visit(@Id Long id, AggregateReference<Customer, Long> customerId, ..., VisitStatus status, @Version Integer version)`.
  Add small `withAssignedCleaner(...)`/`withStatus(...)` methods instead of setters.
- References between aggregates: `AggregateReference<T, Long>`. Name the field `customerId` and it maps to the
  column `customer_id` (the default naming strategy is snake_case).
- The same goes for every field: `visitDate` -> `visit_date`, `startTime` -> `start_time`, `durationMinutes` ->
  `duration_minutes`. A bare `date` field would map to a column called `date`, so the record field names follow
  the column names in `V1__schema.sql`.
- Child collections: `@MappedCollection(idColumn = "cleaner_id") Set<CleanerRestriction> restrictions`. Spring
  Data JDBC rewrites a collection by delete + insert on save. That's fine for these tiny sets.
- Enums are stored as `varchar` (enum name), with a `CHECK` constraint listing the allowed values.
- `ListCrudRepository<Visit, Long>` plus a few derived queries, e.g.
  `List<Visit> findByAssignedCleanerIdAndVisitDate(Long cleanerId, LocalDate visitDate)`, or `@Query` with SQL
  when needed.

**Read side (query classes with `JdbcClient`):**

- `DayBoardQuery`: **one** SQL query for a date (cleaners left-joined to their visits, customers and absences),
  mapped to read-model records (`DayBoardRow`) and grouped per cleaner. No N+1, and the SQL is easy to review.
- `OpenVisitsQuery`: every `NEEDS_REASSIGNMENT` visit from today on, sorted by date and start time.
- `ScheduleQuery`: the input for the ranker and the slot finder, loaded with a fixed number of queries: all
  cleaners' visits and absences for the needed dates, and per cleaner the number of past visits at the customer.
- `ChangeLogQuery`: the change log, newest first, with the date each entry's "Näytä päivä" opens (the visit's
  current date, or the absence's start date). The times are converted to Helsinki wall-clock values on the server,
  so the frontend never parses an instant.
- This is a light CQRS split: repositories for changing aggregates, `JdbcClient` for views.
- Always use named parameters (`:date`), never string concatenation, so SQL injection is impossible.

**Optimistic locking, including the subtle part:**

- `@Version` on `Visit` makes `save()` throw `OptimisticLockingFailureException` if the row changed between *load and
  save within the same request*.
- That alone does **not** detect that the supervisor's *screen* is stale. So the client sends the `version` it
  saw, and the service compares it with the loaded version **before** changing anything; a mismatch means 409.
- Both cases map to the same 409 ProblemDetail (`VERSION_CONFLICT`, see Error handling).
- A retried request is safe too: if the first one succeeded but the response was lost, the retry carries the old
  version and gets 409 instead of changing the visit twice. The UI then refetches and shows the saved state.
- Every write to a visit increments its `version`, including the flagging when an absence is reported. The
  service saves each flagged visit through the repository (a few dozen rows at most), so `@Version` does it. A
  hand-written bulk `UPDATE` would have to set `version = version + 1` itself; otherwise a move dialog opened
  before the absence would still pass the version check.
- `@Version` protects one row at a time. It can't stop two supervisors from reassigning two *different* visits
  to the *same* cleaner at overlapping times at the same moment: both service checks pass, and both saves touch
  different rows. The exclusion constraint closes that gap (see Validation, layer 3).

**Schema and data:**

- Flyway owns the schema (`V1__schema.sql`, ...). Spring Data JDBC never generates DDL.
- The generated `period` column on `visit` is **not** mapped in the `Visit` record (or is marked
  `@ReadOnlyProperty`). Otherwise Spring Data JDBC tries to write it and the insert fails.
- The absence overlap constraint uses an expression (`daterange(start_date, end_date, '[]')`) instead of a
  generated column, so `absence` has nothing to leave unmapped.
- Seed data is **not** in Flyway. It is generated in Java (`DemoDataGenerator`) relative to the injected `Clock`,
  on startup and on reset (see Seed data).

## Error handling (ProblemDetail, RFC 9457)

**Every** error response from `/api/**` is a ProblemDetail (`application/problem+json`). No endpoint returns
Spring's default error JSON, an HTML error page or a stack trace.

**Implementation:**

- `ProblemType` enum: the **single source of truth** for the error catalogue. Each value has the slug, HTTP
  status, Finnish title, a description and what the client should do, e.g.
  `VERSION_CONFLICT("version-conflict", 409, "Tilanne muuttui", …)`. Every error response is built from it, so
  `type`, `code`, `status` and `title` always match.
- `GlobalExceptionHandler`: a `@RestControllerAdvice` that **extends `ResponseEntityExceptionHandler`**. That base
  class already turns Spring MVC's own exceptions (400 for an unreadable body, 404 for no resource, 405, 415,
  method validation and so on) into ProblemDetail. We override its hook so all of them get our extra fields too.
- Own handlers for domain exceptions (`NotFoundException`, `VersionConflictException`, `RuleViolationException`,
  `AbsenceAlreadyExistsException`) and for `DataIntegrityViolationException` /
  `OptimisticLockingFailureException`.
- A final `@ExceptionHandler(Exception.class)` catch-all that returns a generic 500.

**Response shape** (`detail` and `title` in Finnish, `code` is stable for the frontend):

```json
{
  "type": "https://shift-cover.pinkkila.com/problems/validation-failed",
  "title": "Virheellinen pyyntö",
  "status": 400,
  "detail": "Tarkista lomakkeen tiedot.",
  "code": "VALIDATION_FAILED",
  "errorId": "3f2a9c1e-7b1d-4c55-9a0e-2d4b6f8e1a90",
  "errors": [
    {
      "field": "startDate",
      "code": "NotNull",
      "message": "Alkamispäivä on pakollinen."
    }
  ]
}
```

- `type`: one stable URI per error type, `https://shift-cover.pinkkila.com/problems/{slug}`. The base URI is the
  same locally: the type identifies the kind of error, not the server that answered.
- **Documentation pages (should item 2).** RFC 9457 says that dereferencing an `http(s)` type URI should give
  human-readable documentation, so these URIs resolve:
    - `ProblemDocsController` serves `GET /problems/{slug}` as a small Finnish HTML page generated from
      `ProblemType`: status, title, description and what to do. An unknown slug returns 404.
    - The pages can't go out of date, because they come from the same enum as the responses.
    - The text is HTML-escaped (`HtmlUtils.htmlEscape`) even though it's our own.
- `code`: the enum name (`VERSION_CONFLICT`), derived from `ProblemType` and never set by hand. It's an easy value
  for the frontend to switch on, and it always matches `type` one-to-one.
- `errorId`: the request ID from the logging filter (see Logging), so a reported error can be found in the logs.
- `errors[]`: only for 400 validation errors. It never includes the rejected value, so input is never echoed back.
- `violations[]`: only for 422. A list of business-rule codes with Finnish messages, e.g.
  `[{ "code": "OVERLAP", "message": "Päällekkäin toisen käynnin kanssa (matka-aika ja tauko mukaan lukien)" }]`.

**Error catalogue** (one `ProblemType` per row; the slug is the code in kebab-case):

| Situation                                                                                        | Status    | `code`                                          |
|--------------------------------------------------------------------------------------------------|-----------|-------------------------------------------------|
| Bean Validation failed (body or parameters)                                                      | 400       | `VALIDATION_FAILED` (+ `errors[]`)              |
| Malformed JSON, unknown enum value, wrong parameter type (`?date=abc`), missing parameter        | 400       | `MALFORMED_REQUEST`                             |
| Unknown ID or path                                                                               | 404       | `NOT_FOUND`                                     |
| Wrong method / media type                                                                        | 405 / 415 | `METHOD_NOT_ALLOWED` / `UNSUPPORTED_MEDIA_TYPE` |
| Stale client version or concurrent change                                                        | 409       | `VERSION_CONFLICT`                              |
| Absence overlaps one already reported for this cleaner                                           | 409       | `ABSENCE_EXISTS`                                |
| Cleaner already booked at an overlapping time (exclusion constraint, e.g. a concurrent reassign) | 409       | `SCHEDULE_CONFLICT`                             |
| Other database constraint violation                                                              | 409       | `DATA_CONFLICT` (generic detail)                |
| Business rule broken (see the violation codes below)                                             | 422       | `RULE_VIOLATION` (+ `violations[]`)             |
| Anything else                                                                                    | 500       | `INTERNAL_ERROR` (generic detail + `errorId`)   |

Spring MVC can raise more exception types than the catalogue names (406, 413, …). So that `type`, `code`,
`status` and `title` always come from one `ProblemType`, any other 4xx becomes 400 `MALFORMED_REQUEST` and any
other 5xx becomes 500 `INTERNAL_ERROR`.

**Violation codes.** The ranker's blockers and the 422 `violations[]` use the same codes, because both come from
`ScheduleRules`:

| Code                    | Message (fi)                                                          |
|-------------------------|-----------------------------------------------------------------------|
| `CLEANER_ABSENT`        | Poissa                                                                |
| `OVERLAP`               | Päällekkäin toisen käynnin kanssa (matka-aika ja tauko mukaan lukien) |
| `OUTSIDE_WORKING_HOURS` | Työajan ulkopuolella                                                  |
| `MAX_MINUTES_EXCEEDED`  | Päivän enimmäistyöaika ylittyisi                                      |
| `PET_RESTRICTION`       | Ei koirakohteita / Ei kissakohteita (from the restriction)            |
| `DATE_IN_PAST`          | Mennyttä päivää ei voi muuttaa                                        |
| `VISIT_CANCELLED`       | Peruttua käyntiä ei voi muuttaa                                       |
| `VISIT_NOT_OPEN`        | Vain avoimen käynnin voi perua                                        |
| `NO_SUBSTITUTE_NEEDED`  | Käynnillä on vakiosiivooja, eikä tuuraajaa tarvita                    |
| `ALREADY_ASSIGNED`      | Siivooja hoitaa jo tämän käynnin                                      |
| `SAME_TIME`             | Käynti on jo tähän aikaan                                             |
| `INVALID_ABSENCE_RANGE` | Tarkista poissaolon päivät (enintään 14 päivää)                       |

**No-leak rules:**

- `detail` is always written by us for the user. **Never** copy `ex.getMessage()` into a response. Example:
  Jackson's message for a bad enum value contains the full Java class name
  (`com.pinkkila.backend.absence.AbsenceType`). `MALFORMED_REQUEST` returns "Pyynnön muoto on virheellinen."
  instead.
- 500 responses contain only the generic text "Odottamaton virhe. Virhetunnus: …". The stack trace, exception
  message, SQL and constraint names go to the log only.
- `DataIntegrityViolationException` never exposes Postgres text or constraint names. Known constraints are mapped
  to a meaningful code: `ex_absence_cleaner_overlap` becomes `ABSENCE_EXISTS`, and `ex_visit_cleaner_overlap`
  becomes `SCHEDULE_CONFLICT`. The rest become a generic `DATA_CONFLICT`. Read the constraint name from the
  driver (`PSQLException.getServerErrorMessage().getConstraint()`) instead of parsing the message text.
- As a safety net for anything that gets past the advice (e.g. errors thrown in filters):
  `spring.web.error.include-stacktrace=never`, `spring.web.error.include-message=never`,
  `spring.web.error.include-binding-errors=never`, `spring.web.error.include-exception=false`. These are the
  Spring Boot 4 names; the old `server.error.*` properties are no longer read.
- Controllers return **DTO records only, never aggregates**, so a new field in an aggregate can't leak by
  accident.

## Logging

**Setup:**

- SLF4J + Logback (Spring Boot default).
- `dev` profile: plain-text console and SQL logging (`logging.level.org.springframework.jdbc.core=DEBUG`).
- `prod` profile: application packages at INFO. Plain text with `%X{requestId}` in the console pattern (must),
  or Spring Boot structured JSON logging with `logging.structured.format.console=ecs` (should item 1), which
  includes the MDC automatically.
- `dev` is the default profile (`spring.profiles.default: dev`), so the IDE, `bootRun`, `bootTestRun` and the tests
  need no setting. Both containers (the root `compose.yaml` and the deploy compose) set
  `SPRING_PROFILES_ACTIVE=prod` explicitly, and the deploy check confirms `prod` in the startup log. Without it, the
  app would quietly run with SQL logging and without the nightly reset.

**Request ID (correlation ID):**

- `RequestIdFilter` (`OncePerRequestFilter`, highest precedence):
    - reuses an incoming `X-Request-Id` only if it matches `^[A-Za-z0-9-]{1,64}$`. Otherwise it generates a UUID.
      That stops log injection through the header.
    - puts it in the MDC as `requestId`, so every log line of that request carries it.
    - returns it in the `X-Request-Id` response header.
    - clears the MDC in `finally`.
- The same ID is the `errorId` in ProblemDetail. The UI shows it for 500 errors ("Virhetunnus: 3f2a…").
- In a multi-service system you would use Micrometer Tracing instead. For one service, this filter is enough and
  easier to explain.

**What gets logged at which level:**

| Level | When                                         | Example                                                                                                                     |
|-------|----------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------|
| INFO  | Business events, with IDs only               | `absence.reported absenceId=12 cleanerId=3 days=1 affectedVisits=4`                                                         |
| INFO  | Demo data (startup, manual or nightly reset) | `demo.reset trigger=nightly cleaners=7 customers=90 visits=540`                                                             |
| DEBUG | Expected client errors (4xx), one line       | `request.rejected code=VERSION_CONFLICT path=/api/visits/41/reassign`                                                       |
| WARN  | Something unexpected but handled             | `schedule.conflict.db visitId=41 cleanerId=3` (the exclusion constraint caught an overlap the service check missed: a race) |
| ERROR | 5xx, **with** stack trace                    | `request.failed code=INTERNAL_ERROR` + exception                                                                            |

`GlobalExceptionHandler` logs each rejected or failed request once. Spring's base handler would also log every 405
as a WARN, so `logging.level.org.springframework.web.servlet.PageNotFound=error` turns that logger off.

**Never logged:** customer or cleaner names, addresses, phone numbers, emails, message bodies, request/response
bodies, and the absence type. IDs are enough to find everything else in the database.

**Two different logs:** `ChangeEvent` is the *domain audit trail* shown to the supervisor in Muutosloki. Technical
logs are for the developer. Neither replaces the other.

## Validation

Three layers on the server and one on the frontend. Only the server layers are security. The frontend layer is
there for usability.

**1. Controller: request DTOs + Bean Validation**

```java
record ReportAbsenceRequest(
        @NotNull(message = "Siivooja on pakollinen") Long cleanerId,
        @NotNull(message = "Alkamispäivä on pakollinen") LocalDate startDate,
        @NotNull(message = "Päättymispäivä on pakollinen") LocalDate endDate,
        @NotNull(message = "Poissaolon tyyppi on pakollinen") AbsenceType type) {
}

record ReassignRequest(
        @NotNull(message = "Tuuraaja on pakollinen") Long cleanerId,
        @NotNull(message = "Versio on pakollinen") @PositiveOrZero(message = "Virheellinen versio") Integer version) {
}

record RescheduleRequest(
        @NotNull(message = "Päivämäärä on pakollinen") LocalDate date,
        @NotNull(message = "Aloitusaika on pakollinen") LocalTime startTime,
        @NotNull(message = "Versio on pakollinen") @PositiveOrZero(message = "Virheellinen versio") Integer version) {
}

record CancelVisitRequest(
        @NotNull(message = "Versio on pakollinen") @PositiveOrZero(message = "Virheellinen versio") Integer version) {
}
```

- Every constraint has a Finnish `message`, because `errors[].message` is shown to the user as it is.
- `@Valid @RequestBody` on every body.
- Parameter constraints such as `@Min(1) @Max(28) int days` use Spring's built-in method validation. Failures
  become `HandlerMethodValidationException`, which the base handler turns into a 400.
- `spring.jackson.deserialization.fail-on-unknown-properties=true`: unknown fields are a 400, not silently
  ignored.
- There is almost no free-text input (no absence reason), so there is less to validate and less to leak. Any
  string field that is added later gets `@Size(max = …)` and is trimmed server-side.

**2. Service: business rules**

- Rules that depend on time (e.g. "not in the past") are checked here with the injected `Clock`, **not** with
  `@FutureOrPresent`, so tests control time.
- **"In the past" means a date before today** (Europe/Helsinki). The time of day is deliberately ignored, so the
  demo works whenever a reviewer opens it: at 16:00, today's 9:00 visit can still be reassigned. A real system
  would also block changes to visits that have already started. The README says so under Oletukset.
- Absence range: `startDate` today or later, `endDate` not before `startDate`, at most 14 days. A broken range is
  `INVALID_ABSENCE_RANGE` (422), a start in the past `DATE_IN_PAST`.
- A manually entered reschedule date only has to be today or later; the rules then check working days and hours.
- The reassign and reschedule checks, the ranker, the slot finder and the demo data generator all call **the same
  rule code** (`ScheduleRules`). The suggestions and the final save can never disagree, and the seeded days pass
  the same rules.
- Failures throw `RuleViolationException` with a list of rule codes and become 422 with `violations[]`.

**3. Database: the last line of defense**

- `NOT NULL` and foreign keys everywhere.
- `CHECK` constraints: `duration_minutes BETWEEN 30 AND 480`, allowed enum values for status, absence type,
  restriction and pet, `work_start < work_end`, and for absences `end_date - start_date BETWEEN 0 AND 13`.
- **No overlapping absences:** `ex_absence_cleaner_overlap`
  `EXCLUDE USING gist (cleaner_id WITH =, daterange(start_date, end_date, '[]') WITH &&)`. The service checks
  first; the constraint catches the race (two clicks at once) and is mapped to `ABSENCE_EXISTS`.
- **No double booking:** an exclusion constraint makes overlapping visits for the same cleaner impossible.
  ```sql
  CREATE EXTENSION IF NOT EXISTS btree_gist;

  -- inside CREATE TABLE visit (...):
  period tsrange GENERATED ALWAYS AS (
      tsrange(visit_date + start_time,
              visit_date + start_time + make_interval(mins => duration_minutes))
  ) STORED,
  CONSTRAINT ex_visit_cleaner_overlap
      EXCLUDE USING gist (assigned_cleaner_id WITH =, period WITH &&)
      WHERE (status <> 'CANCELLED')
  ```
    - `btree_gist` lets one constraint combine "same cleaner" (`=` on a bigint) with "overlapping time" (`&&`). The
      official Postgres Docker image includes it.
    - `tsrange` (local wall-clock time), not `tstzrange`: a generated column needs an immutable expression, and
      wall-clock time is the right model for visits anyway.
    - The default `[)` bounds allow back-to-back visits (10–12 and 12–14). Cancelled visits don't block anything.
    - It covers overlap only. Travel buffers, the break between visits and max hours depend on locations and
      totals, so they stay in `ScheduleRules`. The service is the main check; the constraint is the safety net
      for races and bugs.
    - A violation (SQLSTATE `23P01`) arrives as a `DataIntegrityViolationException` and becomes 409
      `SCHEDULE_CONFLICT`.

**Frontend**

- **Forms:** Zod schemas mirror the server constraints (including the absence range), used with react-hook-form
  for fast feedback before the request is even sent.
- **API responses:** parsed with Zod. If the contract changes unexpectedly, the UI shows a generic error instead
  of crashing on `undefined`.
- **Errors:** one `apiFetch` wrapper parses every error body with a `ProblemDetail` Zod schema and throws a typed
  `ApiError`:
    - `errors[]` -> `form.setError(field, …)` so each message appears next to its field;
    - `code` -> a Finnish UI message from one mapping file (`errors.ts`);
    - 409 `VERSION_CONFLICT` or `SCHEDULE_CONFLICT` -> refetch the day board, the open visits and the suggestions,
      and show the code's message ("Tilanne muuttui, ehdotukset päivitettiin" / "Siivoojalle ehdittiin juuri
      varata toinen käynti samaan aikaan. Ehdotukset päivitettiin.");
    - 404 `NOT_FOUND` on a visit action -> refetch and say that the demo may have been reset;
    - 500 -> a toast with the `errorId`.
- **XSS:** React escapes text by default, so the rules are:
    - never use `dangerouslySetInnerHTML` (enforced with ESLint's core `no-restricted-syntax` rule);
    - never put user input into `href`/`src`;
    - render the customer message as plain text (`whitespace-pre-line`).
- **Don't strip characters.** Names like "O'Connor" or "Åkerlund" must work. Trim and limit length on input, and
  escape on output.
- **No secrets in the bundle.** Every `VITE_*` variable is public by design.

## Data protection and information leakage

The demo uses only fictional data, but it is built the way a real system handling employee and customer data
should be:

- **No diagnoses, and as little health data as possible.** In Finland the fact that an employee is on sick leave
  is itself health data, so the system stores only the absence type (`AbsenceType`), never a free-text reason.
  In real use, supervisors would otherwise type diagnoses ("flunssa", "selkä kipeä"). The Act on the Protection
  of Privacy in Working Life (laki yksityisyyden suojasta työelämässä) lets an employer process employee health
  data only for specific purposes, such as paying sick pay. That is why a real system needs the type at all (payroll is
  out of scope here).
    - The board shows **"Poissa"** for every type, holidays included. Showing "Loma" for holidays would reveal
      that every other "Poissa" is health related.
    - The child-related type uses the legal term *tilapäinen hoitovapaa* (`CHILD_CARE_LEAVE`) instead of "Lapsen
      sairaus": it is more accurate, and it names the leave, not the child's illness.
    - Change log entries say "Poissaolo: Aino 30.11.–1.12. Avoimiksi merkittiin 4 käyntiä.", never the type.
      They don't inflect names either, because Finnish genitives of arbitrary names can't be built reliably.
- **Work restrictions instead of allergies.** The system needs to know "this cleaner doesn't go to homes with
  dogs", not why. `NO_DOGS` is enough for scheduling and isn't a diagnosis.
- **Customer messages never reveal the reason or employee details.** Templates use first names only (see
  Customer messages).
- **Data minimization.** Key handling stores the type only, never codes. No personal identity numbers. Customer
  notes have a length limit. Drafted messages are not stored. The customer's phone number is only in the response
  of a change, for the message dialog; the day board never carries it.
- **Fake contact data.** Phone numbers are obviously fake. No email is stored, because nothing in the demo uses
  one; if one is ever added, it uses `@example.com` (reserved for examples).
- **API returns only what the view needs.** DTOs, never aggregates (see Error handling).
- **Logs contain IDs, not personal data** (see Logging).

## Substitute ranking (the core logic, a pure function, heavily unit-tested)

`SubstituteRanker.rank(visit, candidates, dayContext) -> List<CandidateEvaluation>`

`dayContext` holds every cleaner's visits that day, the absences that cover the day, and per cleaner the number of
past visits at this customer. `ScheduleQuery` loads it.

Use Java 25 features to keep the result explicit:

```java
sealed interface CandidateEvaluation permits Eligible, Blocked {
}

record Eligible(CleanerSummary cleaner, int score, List<Reason> reasons) implements CandidateEvaluation {
}

record Blocked(CleanerSummary cleaner, List<Blocker> blockers) implements CandidateEvaluation {
}
```

and a pattern-matching `switch` when mapping to API DTOs. Blocked candidates are still returned, so the supervisor
can see *why* someone isn't an option.

**Hard rules (Blocked), with the violation code:**

1. `CLEANER_ABSENT`: an absence covers the date. Shown as "Poissa", without the type.
2. `OVERLAP`: time overlap with their own visits, including travel time from the previous visit and to the next
   one, and the 30-minute break between two visits (see below).
3. `OUTSIDE_WORKING_HOURS`: outside their working hours, or not a weekday.
4. `MAX_MINUTES_EXCEEDED`: the day's working time would exceed `maxMinutesPerDay`. Working time is the visit
   minutes plus the travel time between consecutive visits (the same travel time as in `OVERLAP`, buffer
   included), because travel between customers is working time. The trip from home to the first visit and back
   home is not counted, and neither is the break between visits.
5. `PET_RESTRICTION`: a work restriction conflicts with the customer's pets (e.g. `NO_DOGS` and the customer has
   a dog).

**Soft scoring (Eligible, ranked):**

- Has visited this customer before: the number of past, non-cancelled visits by this cleaner at this customer.
  A strong bonus (continuity and trust), capped so it doesn't override everything else.
- Short travel from the previous location (penalty per km).
- Lighter workload that day (balance).

The score only orders the list. The UI shows the reasons ("Käynyt asiakkaalla 4 kertaa", "1,2 km edellisestä
kohteesta"), never the number.

**Shown, not scored:** the customer's key handling type ("Avain toimistolla"), so the supervisor knows to arrange
the key.

**Travel time:** haversine distance × 1.3 road factor at 25 km/h + 10 min buffer. Simple, deterministic,
documented, and replaceable later with a routing API.

**Break between visits:** after the travel, two visits of a cleaner always have a 30-minute break between them
(lunch). It is a break, not working time, so `maxMinutesPerDay` doesn't count it. It is part of `OVERLAP`
("Päällekkäin toisen käynnin kanssa (matka-aika ja tauko mukaan lukien)"), so the supervisor sees one reason:
the cleaner is busy then.

**Slot finder (reschedule options):** `SlotFinder.find(visit, regularCleaner, context, fromDate, days)`, also a
pure function.

- Candidate start times on a 30-minute grid, starting from the next weekday after today (never today itself, so
  it never suggests a time that has already passed), for `days` days (default and at most 28, so the open visits
  of a 14-day absence still get times after it). The search stops as soon as it has six slots.
- Every candidate slot goes through `ScheduleRules` for the regular cleaner, so absences, overlaps with travel,
  working days and hours and max minutes are all respected. This matters on a weekend: "the next weekday" is then
  the scenario Monday, when Aino is absent.
- Returns six slots, at most two a day: the earliest valid start before 12.00 and the earliest from 12.00 on. Six
  earliest starts on a 30-minute grid would often all fall on one morning; this way the customer gets a choice of
  days and of morning or afternoon.
- Never the visit's own date and start time: the visit is left out of its cleaner's day, so that time would look
  free, and choosing it would be 422 `SAME_TIME`.

## Customer messages (drafted, nothing is sent)

Telling every customer is part of the morning scramble, so the system writes the message for the supervisor.

- `CustomerMessages` (a pure function in `visit`) builds the text. The variant depends on the action and on
  whether the visit was open because of an absence:
    - Reassigned: "Hei {etunimi}! Vakiosiivoojasi on estynyt {pvm}. Käyntisi klo {aika} hoitaa tuuraajana
      {tuuraajan etunimi}."
    - Moved at the customer's request (a `SCHEDULED` visit): "Hei {etunimi}! Käyntisi on siirretty: {uusi pvm}
      klo {aika}."
    - Moved because of an absence (a `NEEDS_REASSIGNMENT` visit): "Hei {etunimi}! Vakiosiivoojasi on estynyt
      {pvm}, joten siirsimme käyntisi: {uusi pvm} klo {aika}. Pahoittelemme muutosta. Jos aika ei sovi, vastaa
      tähän viestiin."
    - Cancelled: "Hei {etunimi}! Käyntisi {pvm} klo {aika} on valitettavasti peruttu. Pahoittelemme. Jos haluat
      sopia uuden ajan, vastaa tähän viestiin."
- `{pvm}` is the weekday and date ("ma 30.11.") and `{aika}` the time ("8.30"), in the same format as the change
  log. A move of any `SCHEDULED` visit, also one with a tuuraaja, gets the customer-request variant.
- The reassign, reschedule and cancel responses are the visit as it is now plus `customerMessage: { firstName,
  phone, text }`. The phone number is only in these responses, never in the day board. The message dialog shows
  the text (plain text, selectable) and the customer's first name and (fake) phone number.
- **"Kopioi viesti"** copies the text with `navigator.clipboard.writeText` (available on HTTPS and localhost). On
  success the button says "Kopioitu" for two seconds; on failure a toast says "Kopiointi ei onnistunut. Valitse
  teksti ja kopioi se itse." The supervisor pastes it into whatever they send messages with.
- Below the buttons, one muted line: "Lähetys hoidettaisiin erillisellä viestipalvelulla, jota tässä demossa
  ei ole." "Valmis" is the primary button and closes the dialog.
- The text isn't stored; the change log records what changed.

**How sending would be added** (a paragraph in the README under Jatkokehitys, and ADR 0005): the change writes an
outbox row in the same transaction as the visit change and its change event, so a message is never lost or sent
for a change that was rolled back. A separate worker sends pending rows through an SMS provider, retries with
backoff, uses the row ID as the idempotency key so a retry never sends twice, and writes the delivery status back.

## REST API

All errors follow the ProblemDetail catalogue above. The 200 responses of reassign, reschedule and cancel include
`customerMessage` (see Customer messages).

Dates are ISO `YYYY-MM-DD` strings and times are `HH:mm` strings (`@JsonFormat`), in requests and responses alike,
so the Zod schemas can check a fixed contract.

```
GET    /api/day?date=YYYY-MM-DD            cleaners + visits + absences for one day
GET    /api/open-visits                     every NEEDS_REASSIGNMENT visit from today on, by date and start time
POST   /api/absences                        {cleanerId, startDate, endDate, type} -> 201 + affected visits | 400 | 404 | 409 | 422
GET    /api/visits/{id}/substitutes         ranked suggestions incl. blocked candidates
POST   /api/visits/{id}/reassign            {cleanerId, version}  -> 200 | 400 | 404 | 409 | 422
GET    /api/visits/{id}/reschedule-options  ?days=1..28 (default 28), free slots for the regular cleaner
POST   /api/visits/{id}/reschedule          {date, startTime, version} -> 200 | 400 | 404 | 409 | 422
                                            (also the normal "siirrä käynti" from the board)
POST   /api/visits/{id}/cancel              {version} -> 200 | 400 | 404 | 409 | 422
GET    /api/events                          change log, newest first, at most 100
GET    /api/demo/scenario                   scenario cleaner, date and state for the "Kokeile näin" hint
POST   /api/demo/reset                      regenerate the demo data relative to today -> 204
GET    /problems/{slug}                     error type documentation (HTML, outside /api; should item 2)
```

## Seed data = demo script

Generate the data **relative to today** (via an injectable `java.time.Clock` in `Europe/Helsinki`, never the
system zone, because the containers run in UTC) on startup, on a manual reset and every night, so the demo always
has a populated "today". If today is a weekend, the board opens on the next weekday, and that weekday is the
scenario date.

**Reset** = truncate the tables and regenerate, in one transaction. Truncate **without** `RESTART IDENTITY`: the ID
sequences keep counting, so a stale browser tab that sends "reassign visit 41, version 0" gets a 404 instead of
changing a new, different visit 41 that also has version 0. The reset button asks first (see Screens, Reset
confirmation). `POST /api/demo/reset` answers 204 and runs the same reset as the startup and the nightly job, logged
as `demo.reset trigger=manual`. It needs no protection that the button doesn't have: anyone may reset the shared demo
by design, so a request from another site can do nothing a visitor can't.

**The demo is shared.** There is no login, so every reviewer sees the same data, and someone may already have
marked Aino absent when the next reviewer arrives. Three cheap safeguards instead of per-visitor sandboxes (which
would add a tenant column to every table, query and constraint):

- **Nightly reset:** `DemoResetJob` runs the same reset at midnight
  (`@Scheduled(cron = "0 0 0 * * *", zone = "Europe/Helsinki")`), behind `app.demo.nightly-reset.enabled`. It runs
  at midnight because the data and the scenario are built for one "today": a later run would leave the hours after
  midnight on a new day whose data has no scenario. Midnight also stays clear of the DST change, which in Finland
  happens between 03:00 and 04:00. It is off in tests, which call the reset directly. It also keeps "today"
  populated when the app runs for weeks without a restart.
- **State-aware hint:** `GET /api/demo/scenario` returns the scenario cleaner, the scenario date and a state
  (`NOT_STARTED`, `IN_PROGRESS`, `COMPLETED`). The "Kokeile näin" banner changes with it (texts below).
- **README note:** "Demo on jaettu: kaikki kokeilijat näkevät samat tiedot. Tiedot nollautuvat joka yö, ja voit
  aloittaa alusta Nollaa demo -painikkeella."

**Size and realism.** The board must look like a real working day, and the hard rules must fire on their own, not
only on hand-made visits.

- 7 cleaners, Monday to Friday, with working hours between 8 and 17: five full-time (`maxMinutesPerDay` 450,
  8–17) and two part-time (300) whose hours sit inside that window, one 8–14 and one 11–17. Hours are agreed per
  person, and the two part-timers cover the morning and the afternoon.
- About 90 customers on fictional streets in real Helsinki/Espoo/Vantaa postal areas, with coordinates inside
  those areas. About 80 % of the contracts are `BIWEEKLY` (joka toinen viikko), the usual rhythm of recurring home
  cleaning, and the rest `WEEKLY`. Visits last 1.5–3 hours (90–180 min; a small flat takes 1.5 h), about 2 h 15 min
  on average.
- **A calendar is regular customers, filled with one-off cleanings as needed.** A full-timer has one weekday and
  a part-timer two without regular customers (part-timers have regular customers on three days), on a rota that
  gives every weekday at least one. On the other days, full-timers have two regular visits (a third on about 15 %
  of days, so the daily maximum still blocks someone on its own) and part-timers one (a second on about 30 %).
  That is about 1.5 regular visits per cleaner per day; with the one-off cleanings, which aren't modelled here,
  about two. About 53 visits a week. A day's first visit starts in the first third of the working day (8.00–11.00
  for a full-timer), and two visits always have the travel and the break between them.
- **Room for tuuraus.** The free calendar time is room for one-off cleanings and for tuuraus. The load is about
  50 % of `maxMinutesPerDay`. Milestone 2b measured why it takes whole free days, not just a lighter load: an open
  visit needs its tuuraaja free for about 3.5–4 hours around it (the visit, plus travel and a break on both
  sides), and every cleaner's first visit is in the morning. At 71 % load and every day packed from the morning,
  only 14 % of an absent cleaner's visits had a tuuraaja and 3 % had two or more options; with lighter days alone
  (45–55 % load), 20–33 %; with the days without regular customers, 84–89 % and 34–43 %.
  **Target:** with every cleaner absent in turn, 75–90 % of their visits have at least one tuuraaja and at least
  30 % have two or more, so the ranking shows and "nobody" stays a real case. A test checks it (see Testing).
- Visits from six weeks back to four weeks ahead (about 540). The past visits are the history behind "has visited
  this customer before". About 5 % of them were done by a substitute, so cleaners other than the regular one have
  history too.
- Fictional names only, obviously fake phone numbers and no email addresses. No real addresses or people.
- The generator must respect every database constraint, including both exclusion constraints, and every rule in
  `ScheduleRules`: it checks every visit it places with `ScheduleRules` itself. A test runs it against
  Testcontainers Postgres, so a generator bug fails in CI instead of breaking the deployed demo.

**Aino's scenario day.** One designated cleaner, Aino, whose day on the scenario date is set up so that reporting
her absence shows **every branch**:

1. a visit with an obvious best substitute (free, close, has been there before) and a second, farther option, so
   the ranking shows,
2. a visit where the closest cleaner is blocked by the "Ei koirakohteita" restriction,
3. a visit with **no** valid substitute, so it has to be rescheduled,
4. a visit that only fits someone who would exceed max hours (blocked) or someone farther away.

The branches hold in the order a reviewer goes through them: giving visits 1, 2 and 4 to their top suggestions,
one after another, leaves each later branch as it was, and visit 3 stays open. The max-hours branch is the last
visit because it can't be anywhere else: with the travel and the break between every two visits, a full-timer's
day that is long enough to reach 450 minutes can take one more visit only at its start or its end.

Aino is full-time (450 min), and her own day must pass `ScheduleRules` too: four short visits close to each
other, e.g. 4 × 90 = 360 min plus about 42 min of travel between them, 402 working minutes. With the three
breaks the day runs from 8.00 to 17.00: the busiest day in the demo, on purpose.

At least one of her visits has `AT_OFFICE` key handling, so the key information shows up in the suggestions.
Every other cleaner has at least two visits that day. `DemoScenarioTests` checks all of this (see Testing).

**The "Kokeile näin" hint** depends on the scenario state. Dates are formatted from the scenario date
(`Intl.DateTimeFormat('fi-FI', …)`, e.g. "ma 30.11."), never "tänään", because on a weekend the scenario date is
the next Monday:

- `NOT_STARTED` (no absence of Aino's covers the scenario date): "Ilmoita Ainon sairauspoissaolo päivälle
  {ma 30.11.} ja katso, miten hänen käyntinsä jaetaan." with the button "Aloita esimerkki", which opens the absence
  dialog filled in for Aino, the scenario date and Sairauspoissaolo.
- `IN_PROGRESS` (an absence of Aino's covers the scenario date, and a visit with Aino as its vakiosiivooja is still
  open on that date or later): "Ainon poissaolo on jo ilmoitettu. Jatka avoimista käynneistä tai aloita alusta
  painamalla Nollaa demo."
- `COMPLETED` (the absence covers the scenario date, and none of those visits is open any more): "Kaikki Ainon
  käynnit on hoidettu. Katso Muutosloki tai nollaa demo ja kokeile uudelleen." The state goes by the vakiosiivooja,
  and "or later" keeps the text true when the absence lasts more than one day.
- Always, as a second line for the normal workflow: "Kokeile myös: avaa mikä tahansa käynti ja siirrä se toiseen
  aikaan."

The hint is a box on Päivänäkymä above the date navigation, and not on Muutosloki. In `COMPLETED`, "Muutosloki" is a
link to the log. The hint is refetched after every change and every reported absence, like the board. While it
loads, a skeleton of its height keeps the board from jumping; if loading fails, it is left out. The name is written as
"Ainon": the example is always about Aino, and the rule against inflecting names (see Data protection) is about names
the code doesn't know.

## Tech stack

**Backend:** Java 25 (LTS), current Spring Boot from start.spring.io, **Gradle (Groovy DSL)**

- Dependencies: Spring Web MVC, **Spring Data JDBC**, PostgreSQL driver, Validation, Flyway (+
  `flyway-database-postgresql`), Actuator health endpoint, Testcontainers + `spring-boot-testcontainers` for
  tests.
- Java toolchain in `build.gradle`: `java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }`. Use the
  Gradle wrapper from start.spring.io.
- Dev database: `spring-boot-docker-compose` (`developmentOnly`, so it is never in the jar, the image or the
  tests) with `backend/compose.yaml`, which holds Postgres only. Running `BackendApplication` from the IDE or with
  `./gradlew bootRun` starts that Postgres, because both run in `backend/`, where Spring Boot looks for the file.
  The root `compose.yaml` is the reviewers' local start (Postgres + app) and isn't used in development.
  `TestBackendApplication` (in `src/test`) with the `@ServiceConnection` Postgres container from
  `TestcontainersConfiguration` works too: `./gradlew bootTestRun` starts the app with a throwaway database.
- **One Postgres version everywhere:** `postgres:18` in Testcontainers, both compose files and the deploy
  compose, never `latest`. A local `latest` tag can be months old, so tests and prod would quietly run different
  versions. From 18 on, the image keeps its data under `/var/lib/postgresql/18/docker`, so the compose volumes
  mount `/var/lib/postgresql`, not `/var/lib/postgresql/data`.
- Package by feature under `com.pinkkila.backend`: `cleaner` (`Cleaner`, `CleanerRestriction`), `customer`
  (`Customer`, `CustomerPet` and `Contract`, because a contract is the customer's agreement), `visit` (including
  `CustomerMessages`), `absence`, `scheduling` (ranker, rules, slot finder, travel time), `audit`, `demo`,
  `dayboard` (read queries), plus `shared` (`ClockConfig`) and `shared.web` (`ProblemType`,
  `GlobalExceptionHandler`, `ProblemDocsController`, `RequestIdFilter`).

**Frontend:** Vite + React + TypeScript (not Next.js; see below), **pnpm** (version pinned in the
`packageManager` field of `package.json`)

- Dependencies approved by this plan: Tailwind + shadcn/ui, lucide-react, TanStack Query (server state,
  invalidation after mutations), Zod (forms, API responses and ProblemDetail), react-hook-form +
  `@hookform/resolvers` with shadcn `Field` components (via react-hook-form's `Controller`). Dev: Vitest,
  Playwright. Toasts use shadcn's `toast` component, built on Base UI's Toast, so they need no package of their
  own (shadcn's Sonner component would add `sonner` and `next-themes`).
- `src/api/client.ts` (`apiFetch`, `ApiError`), `src/api/schemas.ts` (Zod), `src/lib/errors.ts` (code -> Finnish
  message).
- Views: Päivänäkymä (with the Avoimet käynnit panel) and Muutosloki. Two links in the header switch them (not a
  tabs component, because switching views is navigation); no router library. The History API keeps the date, the
  view and open dialogs in the URL (see Screens, Phone).
- Timeline built with CSS grid, a list per cleaner below 768 px (see Screens).
- All UI text in Finnish.

**Why not Next.js:** this is an internal tool behind a Spring API. No SEO, no SSR need. Next would add a second
server and a harder deploy for no visible benefit.

**Packaging:** a multi-stage Dockerfile produces **one image**:

1. `node` stage: `corepack enable && pnpm install --frozen-lockfile && pnpm build` in `frontend/`. Corepack takes
   the pnpm version from `packageManager`.
2. `eclipse-temurin:25-jdk` stage: copy `frontend/dist` into `backend/src/main/resources/static`, then
   `./gradlew bootJar`.
3. `eclipse-temurin:25-jre` runtime stage: copy the jar, run as a **non-root user**.

Same origin means no CORS. In dev, the Vite proxy sends `/api` to `localhost:8080`.

## Repository layout

```
backend/
  build.gradle
  settings.gradle
  gradlew, gradle/wrapper/
  compose.yaml      postgres only, for local development (Spring Boot's Docker Compose support)
  src/main/java/com/pinkkila/backend/{cleaner,customer,visit,absence,scheduling,audit,demo,dayboard,shared,shared/web}
  src/main/resources/application.yaml, application-dev.yaml, application-prod.yaml
  src/main/resources/db/migration/V1__schema.sql
  src/test/java/com/pinkkila/backend/...
frontend/           Vite app (pnpm)
  e2e/              Playwright tests
Dockerfile          multi-stage: node build -> gradle bootJar -> JRE runtime (non-root)
compose.yaml        postgres + app: the local start for reviewers (docker compose up)
deploy/
  docker-compose.prod.yml   caddy + app + postgres, no host ports except Caddy 80/443
  Caddyfile                 HTTPS + security headers
.env.example        committed; .env is git-ignored
.github/workflows/  CI
docs/plans/         this plan
  implementation_plans/     one implementation plan per milestone
docs/adr/           five short ADRs in English, linked from the README
docs/images/        the README's screenshots
LICENSE             MIT
README.md           in Finnish
```

## Testing

- **Unit (JUnit 5 + AssertJ, parameterized, no Spring context):** `SubstituteRanker`, `ScheduleRules`, travel
  time, `SlotFinder`, `CustomerMessages`. Write these first (TDD fits well here, since the rules are clear).
  Including:
    - the day-level "past" rule: with the `Clock` at 16:00, today's 9:00 visit is still allowed and yesterday's is
      not;
    - the slot finder never returns today, weekends or the regular cleaner's absence days. With the `Clock` on a
      Saturday and Aino absent on Monday, it returns no Monday slot for Aino. It returns at most two slots a day,
      one before 12.00 and one from 12.00 on, and never the visit's own time;
    - the absence range rule: an end before the start and a range over 14 days are rejected;
    - the working-time rule: travel between visits counts towards `maxMinutesPerDay`, the trip from home and the
      break between visits don't;
    - the break rule: two visits need the travel plus 30 minutes between them, whichever comes first in the day;
    - **tuuraaja availability** (on the planned demo data): with every cleaner absent in turn on every weekday of
      the next four weeks, 75–90 % of their visits have at least one tuuraaja and at least 30 % have two or more,
      and every hard rule still blocks someone somewhere;
    - the message templates: each of the four variants, and none of them contains an `AbsenceType` name or label;
    - the ranker's blocker codes and the checks' violation codes are the same for the same input.
- **Web layer (`@WebMvcTest`) for error handling:**
    - invalid body -> 400 `VALIDATION_FAILED` with `errors[]` and no rejected values;
    - malformed JSON / bad enum -> 400 `MALFORMED_REQUEST`, and the body contains no `java.`, `com.pinkkila`,
      `Exception` or `jackson` (case-insensitive);
    - a controller that throws `RuntimeException("secret SQL ...")` -> 500 with the generic detail only, and
      `errorId` equals the `X-Request-Id` header;
    - unknown path -> 404 ProblemDetail;
    - `RequestIdFilter`: a valid incoming ID is reused, an invalid one (e.g. with newlines) is replaced;
    - the handler only ever produces `type` values from the enum;
    - (should item 2) every `ProblemType` has a working `/problems/{slug}` page, and an unknown slug returns 404.
- **Repository/query tests (`@DataJdbcTest` + Testcontainers Postgres via `@ServiceConnection`):**
    - aggregate round-trip with child collections, `DayBoardQuery` and `OpenVisitsQuery` SQL, `@Version` conflict,
      CHECK constraints actually reject bad data;
    - visit exclusion constraint: an overlapping visit for the same cleaner is rejected, while a back-to-back
      visit, an overlapping visit for another cleaner and an overlap with a cancelled visit are allowed;
    - absence exclusion constraint: an overlapping range for the same cleaner is rejected, while an adjacent range
      and the same range for another cleaner are allowed;
    - the demo data generator runs without violating any constraint, and `ScheduleRules` accepts every seeded
      visit for its assigned cleaner against the rest of that cleaner's day (every rule except `DATE_IN_PAST`,
      since past visits are history).
- **Integration (`@SpringBootTest` + Testcontainers):**
    - a two-day absence -> the visits on both days are flagged, and `/api/open-visits` returns them in date and
      time order;
    - reassign -> visit + change event written together, and the response contains the customer message;
    - move a `SCHEDULED` visit (normal workflow) and cancel a flagged one -> visit + change event written together;
      a scheduled visit can't be cancelled (422 `VISIT_NOT_OPEN`), and a move to the visit's own time is 422
      `SAME_TIME`;
      a cancelled visit can't be reassigned (422 `VISIT_CANCELLED`), and neither can a visit with its regular
      cleaner (422 `NO_SUBSTITUTE_NEEDED`), while a visit with a tuuraaja can be reassigned to another one, but
      not to the same one again (422 `ALREADY_ASSIGNED`);
    - the scenario state goes `NOT_STARTED` -> `IN_PROGRESS` -> `COMPLETED`, and a reset (the same code the
      nightly job calls) brings it back to `NOT_STARTED`;
    - after a reset, a visit ID from before the reset returns 404 and never reaches a new visit;
    - **`DemoScenarioTests`:** after reporting Aino's absence on the scenario date and giving her visits to their
      top suggestions in order, the substitutes endpoint shows every branch (a top suggestion who has visited
      before, ahead of a farther one; a candidate blocked by `PET_RESTRICTION`; one blocked by
      `MAX_MINUTES_EXCEEDED` with only farther options; a visit where everyone is blocked), one of her visits has
      `AT_OFFICE` key handling, and every other cleaner has at least two visits that day. This turns the seed rule
      into a test instead of a manual check;
    - stale client `version` -> 409, including a move sent with the version seen before an absence flagged the
      visit; reassign to a now-invalid cleaner -> 422 with `violations[]`;
    - overlapping absence -> 409 `ABSENCE_EXISTS`;
    - the safety net on its own: with `ScheduleRules` replaced by a stub that allows everything (`@MockitoBean`), a
      reassign onto an overlapping time hits the constraint and returns 409 `SCHEDULE_CONFLICT`. This is
      deterministic, unlike a real race;
    - (should item 4) concurrent double booking (`@RepeatedTest`): two threads started together with a
      `CountDownLatch` reassign two different visits to the same cleaner at overlapping times. Exactly one succeeds.
      The other gets 409 `SCHEDULE_CONFLICT` (both passed the service check) or 422 (the second already saw the
      first). Either way the database never ends up with an overlap;
    - (should item 3) log capture (`OutputCaptureExtension`) during a reassign: the output contains no customer
      name.
- **Frontend unit (Vitest):** `apiFetch` / ProblemDetail parsing, the code -> message mapping, the hint text
  using the scenario date, and reading the URL state (a missing or invalid `date` falls back to the default day).
- **E2E (Playwright, 2 tests, each run at desktop width and at 375 px as two Playwright projects):**
    - open board -> "Aloita esimerkki" -> save the absence -> open the first open visit -> choose the top
      suggestion -> the dialog shows the customer message -> "Valmis" -> the visit shows under the substitute with
      the Tuuraaja badge;
    - open a visit and go back (`page.goBack()`) -> the dialog closes and the board is still open; then move a
      visit from the board to a suggested slot -> it shows at the new time.
    - How they run: `pnpm test:e2e` starts Vite and the backend (`./gradlew bootTestRun`, a throwaway database),
      reusing either one if it is already running. With `E2E_BASE_URL` set, it runs against that URL instead, e.g.
      `docker compose up`. Both projects share one backend, so the tests run one at a time, each from a fresh demo
      (`POST /api/demo/reset`), and never against the deployed demo. Chromium only.
- **CI (GitHub Actions):** `actions/setup-java` (Temurin 25) + `gradle/actions/setup-gradle` (caching),
  `./gradlew test`; frontend with pnpm (`pnpm/action-setup`): lint (including the `dangerouslySetInnerHTML` ban)
  + typecheck + Vitest + build. On `main`, a third job builds the image and pushes it to GHCR (see Deployment).
  (Should item 5) E2E against compose.
- Manual test checklist in the README (including phone width, the reset button and a check of the response
  headers in the deployed app).

## Deployment (AWS)

- One EC2 `t4g.small`, running `deploy/docker-compose.prod.yml`: Caddy + app + Postgres. 
- **Only Caddy publishes ports (80/443).** Postgres and the app have no `ports:` mapping and are reachable only on
  the internal Docker network.
- **Firewall:** 80 and 443 open, SSH (22) only from your own IP.
- **Secrets:** DB password etc. in `.env` on the server. `.env.example` in the repo, `.env` in `.gitignore`.
- **Actuator:** `management.endpoints.web.exposure.include=health`, `management.endpoint.health.show-details=never`
  and `management.endpoint.health.probes.enabled=false`. Spring Boot 4 enables the liveness and readiness probes
  everywhere; nothing here uses them, and without them `/actuator/health` returns only the status.
  `management.endpoints.web.discovery.enabled=false` removes the `/actuator` listing page, so it returns 404 and
  only `/actuator/health` is reachable.
- **Domain and DNS:** the demo runs at **`https://shift-cover.pinkkila.com`**. `pinkkila.com` is managed in
  Route 53.
    - Give the instance a fixed address: an EC2 **Elastic IP**. Without one, the public IP changes whenever the instance
      is stopped and started.
    - In the `pinkkila.com` hosted zone, add an `A` record `shift-cover` pointing to that IP (TTL 300 while setting
      up). Add an `AAAA` record too if the instance has IPv6.
    - If the domain has CAA records, one of them must allow `letsencrypt.org`.
    - Create the record and check that it resolves (`dig shift-cover.pinkkila.com`) **before** starting Caddy.
      Otherwise the first certificate request fails, and repeated failures run into Let's Encrypt rate limits.
- **Caddyfile** (`deploy/Caddyfile`): Caddy gets and renews the HTTPS certificate for the site address
  automatically. Port 80 must stay open for the certificate challenge and the redirect to HTTPS.
  ```
  shift-cover.pinkkila.com {
      encode zstd gzip
      reverse_proxy app:8080

      header {
          Content-Security-Policy "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'"
          Strict-Transport-Security "max-age=31536000"
          X-Content-Type-Options "nosniff"
          Referrer-Policy "strict-origin-when-cross-origin"
          Permissions-Policy "camera=(), microphone=(), geolocation=()"
          -Server
      }
  }
  ```
  Check that the app still works with this CSP, including "Kopioi viesti".
- JVM flag: `-XX:MaxRAMPercentage=60`, relative to the app container's `mem_limit: 1g` (a heap of about 600 MB).
  Without the limit, the heap could grow to 60 % of the whole 2 GB instance and leave too little for Postgres and
  the OS. Spring profile `prod` (no SQL logging).
- Deploy: GitHub Actions builds a `linux/arm64` image (the `t4g` instance is ARM64) and pushes it to GHCR. On the
  server, run `docker compose pull && docker compose up -d` by hand: SSH is open only from your own IP, so the
  workflow never logs in to the server. The image isn't built on the server, because a Gradle + pnpm build in 2 GB
  next to the running app and Postgres risks running out of memory. To roll back, set `APP_TAG=sha-<short sha>` in
  `.env` (the tag defaults to `latest`) and run the same commands.
- The skeleton is deployed in milestone 1, not at the end.
- **Release check:** open the link in a private window and on a phone, check the response headers (browser dev
  tools or securityheaders.com), and add a free uptime monitor.

## Milestones

1. **Skeleton and foundations:** Gradle project, Vite app, compose, Flyway `V1__schema.sql` (with all
   constraints, including both exclusion constraints), aggregates + repositories, travel time and the five hard
   rules of `ScheduleRules` (TDD; the generator checks every visit it places with them), relative seed generator
   (full size and history) + nightly reset job, `DayBoardQuery` + `GET /api/day`, read-only board in both layouts
   (timeline and phone list) with the text badges ("Poissa", "Avoin", "Tuuraaja", "Peruttu"). **Also:**
   `GlobalExceptionHandler` + error catalogue, `RequestIdFilter`, dev/prod logging profiles, `apiFetch` with
   ProblemDetail parsing. CI (tests + the image to GHCR), deployed with HTTPS and the hardened compose. (These are
   cheap to build first and painful to retrofit.)
2. **Core exception:** absence with a date range and `AbsenceType` -> flagged visits -> ranker (TDD, on the hard
   rules from milestone 1) and the action checks -> open visits panel + visit dialog with suggestions -> reassign
   with validation and 422/409 handling. `DemoScenarioTests` starts here.

   **Then, before milestone 3 (2b): realistic working days.** The working hours 8–17, the break between visits
   and days without regular customers, in the rules and the generator, so that an absence usually has a
   tuuraaja; Aino's scenario day re-tuned. See `implementation_plans/milestone-2b-working-days.md`.
3. **No-substitute path and the normal workflow:** slot finder (TDD) + reschedule options + reschedule (the same
   dialog moves any visit from the board), cancel with confirmation; the four message variants + "Kopioi viesti";
   change log view.
4. **Polish:** hint banner with "Aloita esimerkki" and the scenario `state` behind it, reset with confirmation,
   loading/empty/error states, field errors in forms, every dialog checked at 375 px, CSP check, both E2E tests
   green at both widths.

   **Then, before milestone 5 (4b): layout and style polish.** Every dialog fits a small phone, the open visits
   lead the board, and one accent colour, before the README's screenshots. See
   `implementation_plans/milestone-4b-layout-polish.md`.
5. **Docs:** README (structure below), five ADRs, manual test checklist, screenshots (not a GIF).
6. **Should items**, in the order listed under Scope.

## README checklist (in Finnish)

The top of the README answers exactly what the assignment asks for, each under its own word: the problem, the most
important choices, the testing and the unfinished things (items 3–6, in the assignment's order). From the title,
the first screen shows the demo link, the screenshot at the column's full width (smaller, the board can't be read)
and the start of Kokeile näin. The rest follows, each part kept short.

1. **Title, one sentence, the demo link** (https://shift-cover.pinkkila.com), a one-line stack summary and one
   screenshot (the desktop board).
2. **Kokeile näin:** three steps; no login (a deliberate choice: fictional data only); the demo is shared and
   resets every night. Then two phone screenshots side by side: the ranked tuuraajat and the message dialog.
3. **Ongelma:** why the sick-day scenario and why it matters when the service promise is a vakiosiivooja.
4. **Tärkeimmät valinnat:** one line each, five of them linking to an ADR in `docs/adr/` (in English: context,
   decision, rejected alternatives, consequences):
    - ADR 0001: Spring Data JDBC aggregates + `JdbcClient` read queries instead of JPA.
    - ADR 0002: database safety nets: exclusion constraints against double booking and overlapping absences,
      optimistic locking against stale screens, and the change and its change event in one transaction.
    - ADR 0003: substitute ranking as a pure function over shared `ScheduleRules`, with a simple travel-time
      model.
    - ADR 0004: one shared demo with data generated relative to today, a nightly reset and the day-level "past"
      rule.
    - ADR 0005: a drafted customer message instead of sending, and how sending would be added.
    - Without an ADR: one Docker image; Vite instead of Next.
    - A link to `docs/plans/` (in English), where every decision has its reasons.
5. **Testaus:** what is tested and how to run the tests (`./gradlew test`, `pnpm test`, Playwright), and what each
   needs (Docker for Testcontainers; Playwright's Chromium, installed once).
6. **Keskeneräistä ja jatkokehitys:** what isn't finished yet (the should items not yet built, e.g. the
   `/problems/{slug}` pages that the errors' `type` URIs point to), the known simplifications, the out-of-scope list
   and next steps. Milestone 6 removes each unfinished item's line as it lands.
7. **Käynnistysohje:** first what each start needs: Docker with Compose for `docker compose up`; for development also
   JDK 25 (Gradle doesn't download one), Docker running, and Node 26 with pnpm through Corepack
   (`npm install --global corepack@0.36.0 && corepack enable`, as in the Dockerfile, because Node 25 and newer no
   longer bundle Corepack). Then `docker compose up` -> http://localhost:8080 (the first start builds the image). For
   development: `./gradlew bootRun` (starts Postgres through Docker Compose) or `./gradlew bootTestRun`
   (Testcontainers), plus `pnpm install && pnpm dev`.

Below that, for readers who want more:

- **Koodin rakenne:** where things live: the backend's feature packages (the core in `scheduling`), the frontend's
  folders, the E2E tests, `deploy/` and `docs/`.
- **Virheenkäsittely, lokitus ja validointi:** ProblemDetail catalogue, no-leak rules, the request ID linking UI
  errors to logs, three validation layers and why frontend validation isn't security.
- **Tietosuoja:** no diagnoses and only the absence type (the fact of a sick leave is itself health data),
  "Poissa" for every type, *tilapäinen hoitovapaa* instead of "Lapsen sairaus", work restrictions instead of
  diagnoses, message templates that don't reveal the reason, no personal data in logs.
- **Oletukset:** what I assumed about the supervisor's work without knowing their real process:
    - "in the past" is checked per day, not per hour, so the demo works at any time of day;
    - cleaners collect the keys they need at the start of the working day, so key pick-up time isn't modelled; the
      system only shows where the key is;
    - one cleaner per visit: työparit aren't modelled;
    - an absence is at most 14 days; a longer one would change the contract's vakiosiivooja, which is out of scope;
    - working days are Monday to Friday, and working hours sit between 8 and 17;
    - a cleaner has about two visits a day: regular customers on about 1.5 of them, and one-off cleanings (not
      modelled) fill the rest; full-timers have one weekday and part-timers two without regular customers, and that
      free calendar time is where tuuraus fits;
    - two visits always have a 30-minute break between them, after the travel, and the break isn't working time;
    - recurring visits are weekly or every other week; visits once a month and one-off cleanings aren't
      modelled;
    - the demo has visits from six weeks back to four weeks ahead of today, so the days further away are empty;
    - the daily maximum (`maxMinutesPerDay`) counts travel between visits as working time, but not the trip from
      home to the first visit;
    - one shared demo instead of per-visitor sandboxes.
- **Julkaisu:** CI tests every push and builds the image from `main` into GHCR; on the server Caddy, the app and
  Postgres, with only Caddy publishing ports, HTTPS and the security headers; updates and rollbacks by hand; the
  `prod` profile and the nightly reset.
- **Manuaalinen testilista:** both flows on real phones (an iPhone with Safari, an Android phone with Chrome) and on
  desktop in a private window; the hint's three states; the reset; Back on every dialog; "Kopioi viesti"; a past day,
  a weekend and a row without visits; and on the deployed site HTTPS, the response headers, a console without errors
  or CSP violations and the actuator endpoints.
- A line for the MIT licence.
