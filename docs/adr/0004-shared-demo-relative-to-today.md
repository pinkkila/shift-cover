# 0004 – One shared demo, generated relative to today, with a nightly reset and a day-level "past" rule

- Status: Accepted
- Date: 2026-11-29

## Context

Reviewers open the demo without logging in, on any day and at any time, often on a phone. The demo has to show a full
working day whenever they come: a weekday with seven cleaners and their visits, past visits behind it (the history the
ranker uses), and Aino's scenario ready to try. They all see the same data, so one of them may already be halfway
through the scenario when the next one arrives.

## Decision

- **The data is generated relative to today.** [`DemoDataPlanner`][planner]`.plan(today)` is pure and deterministic:
  a fixed seed gives the same data for the same date. "Today" comes from the injected `Clock` in Europe/Helsinki
  ([`ClockConfig`][clock]), never the system zone, because the containers run in UTC. The visits run from six weeks
  back to four weeks ahead. Aino's scenario day is written by hand, on today's date on a weekday and on the next
  Monday on a weekend, which is also the day the board opens on.
- **A reset replaces all data** ([`DemoDataService`][service]): `TRUNCATE` and the new plan, in one transaction,
  without `RESTART IDENTITY`. It runs on every startup, every night at 00:00 Helsinki time ([`DemoResetJob`][job], in
  the `prod` profile only), and from the "Nollaa demo" button (`POST /api/demo/reset`, 204).
- **One demo for everyone**, with a hint that follows it: `GET /api/demo/scenario` returns the scenario's state
  (`NOT_STARTED`, `IN_PROGRESS`, `COMPLETED`), and the "Kokeile näin" hint changes with it.
- **"In the past" means a date before today.** The time of day is ignored, so at 16.00 today's 9.00 visit can still be
  reassigned or moved.

## Rejected alternatives

- **Seed data in a Flyway migration.** Fixed dates are out of date the next day: the board would open on an empty
  day, and the history would drift into the past.
- **A sandbox per visitor.** It would add a tenant column to every table, query and constraint, for a demo with
  fictional data that anyone may reset.
- **An hour-level "past" rule.** Right for a real system, which should also block changes to visits that have
  already started. In the demo, a reviewer in the afternoon would find every one of Aino's visits locked.
- **The nightly reset at 03.00.** The data and the scenario are built for one "today", so the hours after midnight
  would show a day without the scenario. Midnight also stays clear of the daylight saving change, which in Finland
  happens between 03.00 and 04.00.

## Consequences

- The demo works on any day, at any time. A reviewer on a Saturday gets Monday's board and scenario.
- The demo is shared on purpose. The hint says when the scenario is already under way, and "Nollaa demo" starts it
  over for everyone; its confirmation says so: "Kaikki muutokset poistuvat kaikilta kokeilijoilta."
- The IDs keep counting across resets, so a stale browser tab that sends "reassign visit 41" gets a 404 instead of
  changing a new, different visit 41. The UI closes the dialog and says: "Demo on ehkä nollattu, joten näkymä
  päivitettiin." `TRUNCATE` locks the tables, so a request during a reset sees the old data or the new, never half
  of each.
- The tests choose their own "today" by moving a `MutableClock`, and never sleep. The generator runs against Postgres
  for each day of a week, and every visit it writes passes `ScheduleRules` (`DemoDataServiceTests`).
  `DemoScenarioTests` goes through Aino's scenario on a Tuesday at 16.00 and on a Saturday.
- A real system would add visits from the contracts with a rolling job, and would block changes to visits that have
  started. The README lists both under its assumptions.

[planner]: ../../backend/src/main/java/com/pinkkila/backend/demo/DemoDataPlanner.java
[clock]: ../../backend/src/main/java/com/pinkkila/backend/shared/ClockConfig.java
[service]: ../../backend/src/main/java/com/pinkkila/backend/demo/DemoDataService.java
[job]: ../../backend/src/main/java/com/pinkkila/backend/demo/DemoResetJob.java
