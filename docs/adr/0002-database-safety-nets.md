# 0002 – Database safety nets: exclusion constraints, optimistic locking and one transaction per change

- Status: Accepted
- Date: 2026-11-29

## Context

The demo has no login. In real use, two supervisors can act at the same moment, or one can act on a screen that is
minutes old. Three things must never happen:

1. a cleaner booked for two visits at overlapping times, or given two overlapping absences;
2. a change made on a stale screen, e.g. a tuuraaja chosen for a visit that someone has just moved;
3. a change log that shows a change that didn't happen, or misses one that did.

The services check every rule first ([`ScheduleRules`][rules]). But a check followed by a write is a race: two
requests can both pass the check before either of them writes.

## Decision

**1. Exclusion constraints in Postgres** ([`V1__schema.sql`][schema]):

```sql
period tsrange GENERATED ALWAYS AS (
    tsrange(visit_date + start_time, visit_date + start_time + make_interval(mins => duration_minutes))
) STORED,
CONSTRAINT ex_visit_cleaner_overlap
    EXCLUDE USING gist (assigned_cleaner_id WITH =, period WITH &&) WHERE (status <> 'CANCELLED')
```

and for absences `EXCLUDE USING gist (cleaner_id WITH =, daterange(start_date, end_date, '[]') WITH &&)`. The
`btree_gist` extension lets one index combine "the same cleaner" with "overlapping time". The default `[)` bounds
allow back-to-back visits (10–12 and 12–14), and a cancelled visit blocks nothing. A violation is mapped by the
constraint's name, read from the driver ([`DatabaseConstraints`][constraints]) and never parsed from the message: 409
`SCHEDULE_CONFLICT` or 409 `ABSENCE_EXISTS`, and any other constraint a generic 409 `DATA_CONFLICT`.

**2. Optimistic locking with the client's version.** `Visit` has `@Version`, but that alone only catches a change
between the load and the save of one request. So every visit action also sends the `version` the supervisor saw, and
[`VisitService`][service] compares it with the loaded one before changing anything. Both cases are the same 409
`VERSION_CONFLICT`, and the UI fetches the board, the open visits and the suggestions again: "Tilanne muuttui,
ehdotukset päivitettiin." Every write to a visit increments its version, including the flagging when an absence is
reported: [`AbsenceService`][absence] saves each visit through the repository instead of one bulk `UPDATE`.

**3. The change and its change event in one transaction.** Reassign, reschedule, cancel and reporting an absence are
each one `@Transactional` method that writes the visits and their `ChangeEvent` together.

## Rejected alternatives

- **The service check alone.** Right for one user, but it leaves the window between the check and the write.
- **Pessimistic locking (`SELECT … FOR UPDATE`).** Every path that books a cleaner or reports an absence would have to
  take the right locks in the right order, and a path that forgets one allows a double booking. A constraint can't be
  forgotten: every write goes through it.
- **`SERIALIZABLE` isolation.** It catches the race too, but as a serialization failure that every endpoint has to
  retry, and the rule itself isn't written down anywhere a reviewer can read it.
- **A unique constraint on (cleaner, date, start time).** It stops identical start times only, not a 10–12 visit and
  an 11–13 visit.
- **Last write wins.** A second supervisor would silently overwrite the first one's change, and the customer could be
  told two different things.
- **Writing the change event after the commit,** e.g. from an event listener. The log would miss the change whenever
  the second write failed.

## Consequences

- The database knows only about overlap. Travel time, the 30-minute break, the working hours and the daily maximum
  depend on locations and totals, so they stay in `ScheduleRules`: the services are the main check, and the
  constraints are the net for races and bugs. When the visit constraint fires, it is logged as a WARN
  (`schedule.conflict.db visitId=… cleanerId=…`), because it means two requests raced past the check.
- A retried request is safe. If the response was lost after a successful change, the retry carries the old version
  and gets a 409 instead of changing the visit twice.
- The read side can rely on the constraints: the day board's single query joins the absences without duplicating
  rows, because a cleaner has at most one absence on any day.
- Postgres 18 makes generated columns virtual by default, so `period` is declared `STORED`: the constraint's index
  needs a stored column.
- Tested against Postgres 18 in Testcontainers:
    - `VisitRepositoryTests` and `AbsenceRepositoryTests`: an overlap is rejected, while back-to-back visits, another
      cleaner's visit, a cancelled visit and an adjacent absence are allowed; saving a stale copy fails with
      optimistic locking;
    - `ReassignApiTests`, `RescheduleApiTests` and `CancelApiTests`: a stale version is a 409 that changes nothing,
      also the version seen before an absence flagged the visit;
    - `VisitSafetyNetTests`, the net on its own: with `ScheduleRules` replaced by a stub that allows everything, a
      double booking by reassign or by a move is stopped by the database with 409 `SCHEDULE_CONFLICT`.

  A test with two truly concurrent requests is still to be written (see the README).

[rules]: ../../backend/src/main/java/com/pinkkila/backend/scheduling/ScheduleRules.java
[schema]: ../../backend/src/main/resources/db/migration/V1__schema.sql
[constraints]: ../../backend/src/main/java/com/pinkkila/backend/shared/DatabaseConstraints.java
[service]: ../../backend/src/main/java/com/pinkkila/backend/visit/VisitService.java
[absence]: ../../backend/src/main/java/com/pinkkila/backend/absence/AbsenceService.java
