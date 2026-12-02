# 0003 – Substitute ranking as a pure function over shared scheduling rules

- Status: Accepted
- Date: 2026-11-29

## Context

When a cleaner is absent, the supervisor needs to know for each open visit who could take it and why, and who
can't and why not. The same rules decide several things: whether a cleaner may take a visit (reassign), whether a
visit may move to a new time (reschedule), which times to suggest, and whether the generated demo data is a valid
schedule at all. If the suggestions and the final save used different code, a suggested tuuraaja could be refused
when chosen, or a refused one never suggested.

## Decision

- **One rule method:** [`ScheduleRules`][rules]`.check(cleaner, proposedVisit, otherVisitsThatDay, absences)`
  returns the broken rules as violation codes, in a fixed order: `CLEANER_ABSENT`, `OVERLAP` (including the travel
  and a 30-minute break between two visits), `OUTSIDE_WORKING_HOURS` (also weekends), `MAX_MINUTES_EXCEEDED` (the
  visit minutes plus the travel between visits) and `PET_RESTRICTION`. It is pure: no database, no clock, no state.
- **Everything calls it:** the reassign and reschedule checks in `VisitService`, the ranker, the slot finder and the
  demo data generator.
- **[`SubstituteRanker`][ranker]`.rank(visit, candidates, day)` is pure too.** [`ScheduleQuery`][query] loads its
  input with a fixed number of queries, and the ranker returns a sealed `CandidateEvaluation`: `Eligible` with a
  score and reasons, or `Blocked` with the violations. The API's response record maps it with a pattern-matching
  `switch`.
- **The score only orders the list:** `10 × min(past visits at the customer, 4) − 5 × km from the previous location −
  minutes already planned that day ÷ 15`. The UI shows the reasons instead ("Käynyt asiakkaalla 4 kertaa",
  "1,2 km edellisestä kohteesta", "1 muu käynti samana päivänä"), never the number.
- **A simple travel-time model** ([`TravelTime`][travel]): the straight-line (haversine) distance × 1.3 for the
  roads, at 25 km/h, rounded up, plus a 10-minute buffer for parking and getting in.
- **The slot finder** ([`SlotFinder`][slots]) runs the same check for the vakiosiivooja on a 30-minute grid and
  returns at most two times a day (the earliest before 12.00 and the earliest from 12.00 on), six in all.

## Rejected alternatives

- **The rules in SQL.** Filtering the candidates in the query would put the travel and break arithmetic in SQL, as a
  second copy next to the save's check, and a blocked cleaner would disappear instead of showing why.
- **A routing API for the travel time.** More accurate, but an API key, a network call for every candidate and
  results that change from day to day, so the rules couldn't be tested with fixed numbers. `TravelTime.minutes` is
  the one place to replace if it is ever needed.
- **Showing the score.** A number doesn't tell the supervisor anything they can act on, or explain to the customer.
  The reasons do.

## Consequences

- A suggestion is never refused for a rule when it is chosen. The only exception is data that changed in between,
  which the version check catches (409, see [ADR 0002](0002-database-safety-nets.md)).
- The ranker's blockers and the 422 `violations[]` are the same codes with the same Finnish messages, and a test
  checks that the ranker reports exactly what `ScheduleRules` says for the same input.
- The rules and the ranking are tested without Spring or a database (`ScheduleRulesTests`, `SubstituteRankerTests`,
  `SlotFinderTests`, `TravelTimeTests`), with exact boundaries: with the travel plus exactly 30 minutes between two
  visits they fit, and a minute less is `OVERLAP`. The score's weights are pinned by examples: four past visits beat
  a trip 7 km shorter, but not 9 km shorter.
- The generated demo data passes the same rules, so no generated day is one that the rules would refuse.
  `SubstituteAvailabilityTests` runs them over the planned data with every cleaner absent in turn on every weekday of
  the next four weeks: 75–90 % of their visits have a tuuraaja and at least 30 % have two or more, so the ranking
  shows and "nobody" stays a real case.
- The travel time is an estimate: no traffic and no public transport. The buffer and the break absorb some of the
  error.
- `ScheduleRules` is an instance, not a static class, only so that one test can replace it with a stub that allows
  everything and prove that the database still refuses a double booking (ADR 0002).

[rules]: ../../backend/src/main/java/com/pinkkila/backend/scheduling/ScheduleRules.java
[ranker]: ../../backend/src/main/java/com/pinkkila/backend/scheduling/SubstituteRanker.java
[query]: ../../backend/src/main/java/com/pinkkila/backend/visit/ScheduleQuery.java
[travel]: ../../backend/src/main/java/com/pinkkila/backend/scheduling/TravelTime.java
[slots]: ../../backend/src/main/java/com/pinkkila/backend/scheduling/SlotFinder.java
