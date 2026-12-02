# 0001 – Spring Data JDBC aggregates and `JdbcClient` read queries instead of JPA

- Status: Accepted
- Date: 2026-11-29

## Context

The backend has six aggregates: `Cleaner` (with its work restrictions), `Customer` (with its pets), `Contract`,
`Visit`, `Absence` and `ChangeEvent`. The writes are small: a visit gets a new cleaner, a new time or a new status, an
absence is saved, a change event is written. The reads are the heavy part: the day board joins cleaners, absences,
visits and customers for one date, and the substitute ranker needs every cleaner's day at once.

The schema carries rules of its own (exclusion and `CHECK` constraints, see
[ADR 0002](0002-database-safety-nets.md)), so it is written by hand anyway. Every query should be SQL that a reviewer
can read and that the tests run against real Postgres.

## Decision

- **Write side: Spring Data JDBC.** Each aggregate is an immutable Java record with one `ListCrudRepository`. Child
  rows are saved and loaded with their root (`@MappedCollection`), and aggregates refer to each other by ID only
  (`AggregateReference`). A change is a new record from a small method such as [`Visit`][visit]`.withStatus(…)`,
  not a setter. `Visit` has `@Version` for optimistic locking.
- **Read side: plain SQL through `JdbcClient`**, in query classes that map rows straight to read-model records:
  [`DayBoardQuery`][dayboard] (the whole board in one query), `OpenVisitsQuery`, [`ScheduleQuery`][schedule] (the
  input of the ranker and the slot finder in a fixed number of queries, however many cleaners and days),
  `ChangeLogQuery` and `ScenarioQuery`. Always with named parameters (`:date`), never string concatenation.
- **Flyway owns the schema** ([`V1__schema.sql`][schema]). Nothing generates DDL.
- Controllers return DTO records, never aggregates, so a new field in an aggregate can't leak into the API.

## Rejected alternatives

- **JPA (Hibernate).** Lazy loading, dirty checking and the persistence context work out of sight: a getter can run a
  query, and a changed field is saved without a call to `save()`. The board and the ranker would need hand-written
  queries anyway to avoid N+1 queries, so JPA's mapping would only serve a handful of simple writes.
- **`JdbcClient` for the writes too.** Every insert and update by hand, with the version check written into each one.
  Spring Data JDBC saves an aggregate with its children and handles `@Version`, and stays as predictable: `save()`
  writes there and then, with SQL that shows in the log.

## Consequences

- What runs is what the code says. There is no lazy loading and no dirty checking, and the `dev` profile logs every
  SQL statement.
- The read side is hand-written SQL to review, and its row mapping is code. Its tests run it against Postgres 18 in
  Testcontainers (`DayBoardQueryTests`, `OpenVisitsQueryTests`, `ChangeLogQueryTests`).
- The record fields follow the column names (`visitDate` maps to `visit_date`), because the default naming strategy
  maps camelCase to snake_case.
- The generated `period` column (see ADR 0002) isn't in the `Visit` record, so Spring Data JDBC never tries to write
  it.
- Spring Data JDBC rewrites a child collection by delete and insert on every save. That is fine here: a cleaner's
  restrictions and a customer's pets are sets of at most two.
- A light CQRS split: repositories change aggregates, and query classes read views. A view never loads an aggregate it
  doesn't need.

[visit]: ../../backend/src/main/java/com/pinkkila/backend/visit/Visit.java
[dayboard]: ../../backend/src/main/java/com/pinkkila/backend/dayboard/DayBoardQuery.java
[schedule]: ../../backend/src/main/java/com/pinkkila/backend/visit/ScheduleQuery.java
[schema]: ../../backend/src/main/resources/db/migration/V1__schema.sql
