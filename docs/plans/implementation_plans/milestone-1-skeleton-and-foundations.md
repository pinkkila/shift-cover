# Implementation plan: Milestone 1 – Skeleton and foundations

Status: **draft for review** (2026-11-29). The source of truth stays `docs/plans/main-plan.md`. This file only
breaks milestone 1 into small steps that can each be reviewed on their own. If the two ever disagree, the main
plan wins and this file is corrected.

## Goal

At the end of milestone 1, `https://shift-cover.pinkkila.com` shows a **read-only day board** for today (or the
next weekday on a weekend): 7 cleaners and a full set of seeded visits, as a timeline at 768 px and wider and as a
list per cleaner on a phone. Underneath it, the foundations are in place, because they are cheap now and painful
to retrofit: the schema with every constraint, the aggregates, the hard scheduling rules, the relative seed
generator with a nightly reset, ProblemDetail errors, request IDs in the logs, `apiFetch`, CI and the hardened
deployment.

**Done when**

- [x] `./gradlew test` and `pnpm lint && pnpm typecheck && pnpm test && pnpm build` pass locally and in CI.
- [x] `docker compose up` in the repo root serves the app at http://localhost:8080.
- [x] `./gradlew bootRun` (or `BackendApplication` in the IDE) starts Postgres from `backend/compose.yaml` through
  Docker Compose.
- [x] The deployed site works over HTTPS on a phone and in a private window, sends the security headers, and the
  board shows today's (or the next weekday's) visits.
- [x] Every error from `/api/**` is a ProblemDetail with an `errorId`. A 5xx's `errorId`, the one the UI shows, is
  on its ERROR line in the server log. A 4xx is a DEBUG line, so it isn't logged in prod.

## In and out of this milestone

**In:** everything in milestone 1 of the main plan, including the five hard rules of `ScheduleRules` that moved
here (the generator checks every visit it places with them).

**Out (later milestones):** reporting absences, the ranker, the visit dialog and every visit action, the open
visits panel, customer messages, the change log view, the hint banner, the reset endpoint and button, Playwright.
What exactly moves to milestone 2 is listed at the end, so nothing gets lost.

## Decisions (approved 2026-11-29)

The main plan left these open. All of them were approved on 2026-11-29, and the ones that change the main plan's
content (1, 2, 3, 4, 8, 9, 14 and 16) are edited into it.

| #  | Decision                                                                                                                                                                         | Why                                                                                                                                                                                                         |
|----|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1  | Two more feature packages: `cleaner` (`Cleaner`, `CleanerRestriction`) and `customer` (`Customer`, `CustomerPet`, `Contract`).                                                    | The main plan's package list has no home for these three aggregates. `Contract` goes with `Customer` because a contract is the customer's agreement.                                                         |
| 2  | Names are stored as `first_name` + `last_name`, for cleaners and customers alike.                                                                                                | Messages and the board use first names ("Hei Liisa!", "Bea"). Splitting a full name breaks on names like "Anna Maria Virtanen".                                                                              |
| 3  | No email column.                                                                                                                                                                 | Nothing in the demo uses an email (data minimization). The `@example.com` rule applies if one is ever added.                                                                                                |
| 4  | `spring.profiles.default: dev`. Both containers (the root `compose.yaml` and the deploy compose) set `SPRING_PROFILES_ACTIVE=prod` explicitly, and the deploy checks (steps 5 and 15) confirm `prod` in the startup log. | No run configuration has to set a profile: the IDE, `bootRun` and `bootTestRun` get `dev` by default. Tests run with `dev` too, which only makes the test output more verbose (SQL and the app's DEBUG lines). Without the variable, a container would quietly run `dev`: SQL logging in prod and no nightly reset. |
| 5  | The board's default date comes from `GET /api/demo/scenario`, built now without `state` (that is added in milestone 2).                                                          | The server owns "today" (the injected `Clock`, Europe/Helsinki) and the weekend rule, so the frontend never computes "today" from the device clock. The hint banner later uses the same endpoint.          |
| 6  | Date picker: previous/next buttons plus a native `<input type="date">`.                                                                                                           | shadcn's Calendar needs `react-day-picker` and `date-fns`, which the plan doesn't list. The native input opens the phone's own picker, and its value is already `YYYY-MM-DD`, so nothing is parsed with `new Date(string)`. |
| 7  | Remove the template's `ThemeProvider` (dark mode toggled by a hidden "d" key).                                                                                                   | The plan has no dark mode. A hidden hotkey would surprise a reviewer, and one theme is one set of states to check at 375 px.                                                                                |
| 8  | Times in the API are `"HH:mm"` strings (`@JsonFormat`). Dates are ISO `YYYY-MM-DD`. Step 12's MockMvc test asserts one `startTime` exactly. | It's a fixed contract that the Zod schemas can check, whatever Jackson's default for `LocalTime` is. A forgotten `@JsonFormat` then fails a backend test, not only the Zod check in the browser. |
| 9  | Exceptions that the catalogue doesn't name: an unmapped 4xx becomes 400 `MALFORMED_REQUEST`, an unmapped 5xx becomes 500 `INTERNAL_ERROR`. A missing request parameter is `MALFORMED_REQUEST`. | `type`, `code`, `status` and `title` must always come from one `ProblemType`. Spring can raise more exception types (406, 413, …) than the catalogue lists.                                                 |
| 10 | The image job runs natively on GitHub's arm64 runner (`ubuntu-24.04-arm`). | No QEMU emulation and no platform flags in the Dockerfile. The runner is free for public repositories, and this one is public. |
| 11 | Two compose files: `backend/compose.yaml` for development (Postgres only, port `127.0.0.1:5432:5432`) and the root `compose.yaml` for reviewers (Postgres + app, Postgres publishes no port). | Spring Boot finds the dev file in its working directory without extra properties, and the fixed port suits IntelliJ's database tool. In the reviewer file, the app reaches Postgres over the internal Docker network, so it can never clash with a Postgres already on the reviewer's machine. |
| 12 | Delete the template leftovers: `frontend/README.md`, the template `App`, `vite.svg`, `react.svg`. A small SVG favicon of our own in `public/` replaces `vite.svg`. | The README is the root one (milestone 5). Template leftovers look unfinished to a reviewer. Without a favicon link, browsers request `/favicon.ico`, which gets a 404 and leaves a blank tab icon. |
| 13 | Fix the `typecheck` script to `tsc -b`.                                                                                                                                           | `tsc --noEmit` with the root `tsconfig.json` (`"files": []`) checks **0 files** today. Only `pnpm build` really type-checks.                                                                                |
| 14 | Render the board's badges ("Poissa", "Avoin", "Tuuraaja", "Peruttu") now. The badge mapping is a plain function with a Vitest test. | `/api/day` returns status and the substitute flag anyway, and the seeded history already has substitute visits on past days. Only "Tuuraaja" can be seen in milestone 1: the seed has no absences and no open or cancelled visits (a seeded cancellation would have no change log entry), so the test covers the others. |
| 15 | Basic loading, empty, weekend and error states now; milestone 4 polishes them.                                                                                                    | The board isn't usable without them.                                                                                                                                                                         |
| 16 | The `Clock` bean lives in `shared` (`ClockConfig`) and is `Clock.system(ZoneId.of("Europe/Helsinki"))`, never `systemDefaultZone()`. Tests use a `MutableClock` (a `Clock` subclass they move by hand) in the same zone. | One place for time, as CLAUDE.md requires, and tests move the clock instead of sleeping. The containers run in UTC: with the system zone, the midnight reset (22:00 UTC, 21:00 in summer) would build the data for the previous day. |
| 17 | Each domain exception gets its handler in the milestone that first throws it (all in milestone 2).                                                                                | Each handler is then tested through a real endpoint. Milestone 1 builds the complete `ProblemType` catalogue, the handler and every Spring MVC error path.                                                   |

## Resolved: nightly reset at 00:00

Approved and edited into the main plan: the nightly reset runs at `0 0 0 * * *` (Europe/Helsinki) instead of
03:00. The seed data and the scenario are built for one "today". With a 03:00 reset, the hours after midnight
would point to a new date whose data is an ordinary generated day without Aino's scenario. Midnight also stays
clear of the DST change: in Finland the clocks jump from 03:00 to 04:00 on the last Sunday of March.

## Step order

Steps 1–5 build a walking skeleton and deploy it early, as the main plan asks, so DNS, HTTPS, the arm64 image and
memory limits are proven before any feature depends on them. Steps 6–14 then build the foundations and the
board, and step 15 redeploys and checks everything.

Each step is one commit (a few for steps 11 and 14) that you review before I go on. After every step the
relevant checks pass (`./gradlew test`, or the frontend scripts).

**Tracking:** tick a box when its item is done. A step is done when its **Done when** box is ticked (or, for a
step without one, all its boxes).

---

### Step 1 – Backend scaffold to the plan

- [x] `TestcontainersConfiguration`: `postgres:latest` → `postgres:18`.
- [x] Move the root `compose.yaml` to `backend/compose.yaml`, the dev file (decision 11): `name: shift-cover-dev`, `postgres:18`, local-only
  credentials (`shiftcover` / `shiftcover`), a `pg_isready` healthcheck, a named volume on `/var/lib/postgresql`
  (Postgres 18 layout) and the port `127.0.0.1:5432:5432`. Spring Boot finds it without any
  `spring.docker.compose.*` properties.
- [x] `application.yaml` (shared):
    - `spring.profiles.default: dev`;
    - the error safety net `spring.web.error.include-stacktrace: never`, `include-message: never`,
      `include-binding-errors: never`, `include-exception: false` (the Spring Boot 4 names; the old
      `server.error.*` properties are no longer read);
    - `management.endpoints.web.exposure.include: health`, `management.endpoint.health.show-details: never`,
      `management.endpoint.health.probes.enabled: false` (Spring Boot 4 enables the liveness and readiness probes
      everywhere, and nothing here uses them).
- [x] `application-dev.yaml`: `logging.level.org.springframework.jdbc.core: DEBUG`,
  `logging.level.com.pinkkila.backend: DEBUG`.
- [x] `application-prod.yaml`: `logging.level.com.pinkkila.backend: INFO`, `app.demo.nightly-reset.enabled: true`.
- [x] `build.gradle`: `bootJar { archiveFileName = 'app.jar' }`, so the Dockerfile doesn't depend on the version.
- [x] **Check:** `bootRun` runs with `backend/` as its working directory, so Spring Boot finds
  `backend/compose.yaml`. The IntelliJ run configuration needs `backend/` as its working directory too. `.idea`
  isn't tracked, so if that isn't the default, you set it by hand.
- [x] **Done when:** `./gradlew test` passes against Postgres 18; `./gradlew bootRun` starts Postgres from
  `backend/compose.yaml` and the app, and `/actuator/health` returns `{"status":"UP"}` and nothing else.

### Step 2 – Frontend scaffold cleanup and tooling

- [x] `index.html`: `lang="fi"` and the title "Työnjohto (demo)". A small SVG favicon of our own in `public/`
  replaces the Vite one (decision 12).
- [x] Remove the template `App` content, `ThemeProvider` (decision 7), `src/assets/react.svg`, `public/vite.svg`
  and `frontend/README.md` (decision 12). `App` becomes a Finnish placeholder with the header "Työnjohto (demo)".
- [x] `vite.config.ts`: `server.proxy: { "/api": "http://localhost:8080" }`.
- [x] Scripts: `"typecheck": "tsc -b"` (decision 13), `"test": "vitest run"`.
- [x] Dependencies, both listed in the plan: `zod` and, as a dev dependency, `vitest`. The milestone-1 tests are
  plain functions, so no `jsdom` is needed.
- [x] ESLint: a `no-restricted-syntax` rule with the selector `JSXAttribute[name.name='dangerouslySetInnerHTML']`
  and a clear message, replacing `react/no-danger`.
- [x] **Done when:** lint, typecheck, test and build pass. `eslint.config.test.ts` (Vitest, type-checked through
  `tsconfig.node.json`) proves that a `dangerouslySetInnerHTML` makes lint fail and that ordinary JSX passes.

### Step 3 – Dockerfile and the local full stack

- [x] `Dockerfile`, three stages as in the main plan:
    1. `node:26-slim`: `corepack enable && pnpm install --frozen-lockfile && pnpm build` in `frontend/`.
       **Check:** Node 25 and newer may no longer bundle Corepack. If the image has none, the stage runs
       `npm install -g corepack` first.
    2. `eclipse-temurin:25-jdk`: copy `backend/`, copy `frontend/dist` into `src/main/resources/static`, run
       `./gradlew bootJar --no-daemon`.
    3. `eclipse-temurin:25-jre`: a system user `app`, the jar copied, `USER app`,
       `ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "/app/app.jar"]`.

  BuildKit cache mounts for `~/.gradle` and the pnpm store keep rebuilds fast.
- [x] `.dockerignore`: `.git`, `**/node_modules`, `**/build`, `**/.gradle`, `frontend/dist`, `docs`, `.env`,
  `.idea`. It keeps the build context small, and nothing outside `frontend/` and `backend/` can end up in an
  image.
- [x] A new root `compose.yaml`, the reviewers' local start (decision 11):
    - `postgres:18` with the same healthcheck and volume layout as the dev file, but **no** `ports:`;
    - `app`: `build: .`, `SPRING_PROFILES_ACTIVE: prod`, datasource variables pointing at `postgres:5432`,
      `depends_on` with `condition: service_healthy`, port `127.0.0.1:8080:8080`.

  Both files name their Compose project explicitly (`name: shift-cover` and `name: shift-cover-dev`), so they
  get separate containers and volumes, and dev data never mixes with the reviewer stack. Without `name:`,
  Compose would use the directory names, and `backend` is so generic that another project's
  `backend/compose.yaml` would share the dev containers and volume.
- [x] **Done when:** `docker compose up` in the repo root serves the placeholder at http://localhost:8080 and
  `/actuator/health` is UP, and `./gradlew bootRun` still uses only `backend/compose.yaml`.

### Step 4 – CI and the image (`.github/workflows/ci.yml`)

- [x] `backend` job (every push and PR): `actions/setup-java` (Temurin 25), `gradle/actions/setup-gradle`,
  `./gradlew test`. Testcontainers uses the runner's Docker.
- [x] `frontend` job: `pnpm/action-setup` (reads `packageManager`), `actions/setup-node` (Node 26, pnpm cache),
  `pnpm install --frozen-lockfile`, then lint, typecheck, test and build.
- [x] `image` job (only on pushes to `main`, after both jobs pass): `ubuntu-24.04-arm`,
  `permissions: packages: write`, `docker/login-action` with `GITHUB_TOKEN`, `docker/build-push-action` with the
  GitHub Actions cache. Tags: `ghcr.io/<owner>/shift-cover:latest` and `:sha-<short sha>`, the second one for
  rollbacks.
- [x] Action versions are pinned to their current major versions, checked when the step is written.
- [x] **Your one-time step:** make the GHCR package public (package settings), so the server can pull without
  credentials. The repository is public anyway, and the image holds no secrets.
- [x] **Done when:** a push to `dev` runs both test jobs, and a push to `main` publishes the image.

### Step 5 – First deployment (the skeleton)

**Repo files:**

- [x] `deploy/docker-compose.prod.yml`:
    - `name: shift-cover-prod`, for the same reason as in Step 3: otherwise Compose names the project after the
      `deploy` folder.
    - `caddy:2` with ports 80/443, `deploy/Caddyfile` mounted read-only, and volumes for `/data` and
      `/config`. The certificates live in `/data`: without that volume, every restart requests new ones and runs
      into Let's Encrypt rate limits.
    - `app` from GHCR with `SPRING_PROFILES_ACTIVE=prod`, the datasource from `.env` and no `ports:`.
        - The image is `ghcr.io/pinkkila/shift-cover:${APP_TAG:-latest}`, so `APP_TAG=sha-<short sha>` in `.env`
          rolls back to an earlier build (the `sha-` tags from Step 4).
        - `mem_limit: 1g`: `-XX:MaxRAMPercentage=60` is relative to the container's limit, which gives a heap of
          about 600 MB. Without a limit, the heap could grow to 60 % of the whole 2 GB instance.
    - `postgres:18` with a volume on `/var/lib/postgresql`, a healthcheck and no `ports:`.
    - `restart: unless-stopped` everywhere. Required variables fail fast: `${POSTGRES_PASSWORD:?…}`.
- [x] `deploy/Caddyfile`: as in the main plan (HTTPS, compression, the security headers, `-Server`).
- [x] `.env.example` in the repo root, as in the main plan's layout: `POSTGRES_PASSWORD` (required) and `APP_TAG`
  (optional). `.gitignore` didn't cover `.env` yet, so it was added there. On the server:
  `docker compose -f deploy/docker-compose.prod.yml --env-file .env pull`, and the same with `up -d`.
- [x] Found in the deployment check: `/actuator` returned a listing page with `http://` links (the app doesn't
  know that Caddy terminated HTTPS). `management.endpoints.web.discovery.enabled: false` in `application.yaml`
  turns it into a 404, so only `/actuator/health` is reachable.

**Your AWS steps (I can't do these), in this order:**

- [x] An EC2 `t4g.small` (arm64, e.g. Ubuntu 24.04) with Docker Engine and the Compose plugin. A 1–2 GB swap file
  is a cheap safety net next to the JVM and Postgres in 2 GB of RAM.
- [x] An Elastic IP. A security group with 80 and 443 open to everyone, and 22 only from your own IP.
- [x] In Route 53, an `A` record `shift-cover` pointing to the Elastic IP (TTL 300). If `pinkkila.com` has CAA
  records, one of them must allow `letsencrypt.org`. Check that `dig shift-cover.pinkkila.com` resolves
  **before** starting Caddy.
- [x] Clone the repo (or copy `deploy/` and `.env.example`), create `.env`, then pull and `up -d`.

- [x] **Done when:** the placeholder loads over HTTPS, `curl -I` shows the headers from the Caddyfile,
  `/actuator/health` returns only the status, ports 5432 and 8080 can't be reached from outside, and
  `docker compose logs app` shows that the `prod` profile is active (decision 4).

### Step 6 – Request ID and logging

- [x] `shared.web.RequestIdFilter` (`OncePerRequestFilter`, `@Order(HIGHEST_PRECEDENCE)`), exactly as in the main
  plan: it reuses `X-Request-Id` only if it matches `^[A-Za-z0-9-]{1,64}$`, otherwise generates a UUID; puts it in
  the MDC as `requestId`; sets the response header; clears the MDC in `finally`.
- [x] `logging.pattern.level: "%5p [%X{requestId:-}]"` in `application.yaml`, so every line carries the ID in both
  profiles. (ECS JSON is should item 1, not this milestone.)
- [x] **Tests** (plain unit tests with `MockHttpServletRequest` and `MockFilterChain`): a valid ID is reused and
  echoed; an ID with a newline, one of 65 characters and an empty one are each replaced; the MDC holds the ID
  inside the chain and is cleared afterwards, even when the chain throws.

### Step 7 – The error catalogue and `GlobalExceptionHandler`

- [x] `shared.web.ProblemType`: all 11 types of the main plan's catalogue (405 and 415 share a row there), each
  with slug, HTTP status, Finnish title, description and what to do. `typeUri()` is
  `https://shift-cover.pinkkila.com/problems/` + slug, and `code` is `name()`. The descriptions are written now,
  so the `/problems/{slug}` pages (should item 2) only need a controller.
- [x] One factory method builds every body: `type`, `title`, `status`, our own Finnish `detail`, `code`, and
  `errorId` from the MDC.
- [x] `GlobalExceptionHandler extends ResponseEntityExceptionHandler` overrides
  `handleExceptionInternal(ex, body, headers, statusCode, request)`. It keeps the base class's headers (e.g.
  `Allow` on a 405) and replaces the body:

  | Exception                                                                                            | `ProblemType`                                   |
  |------------------------------------------------------------------------------------------------------|-------------------------------------------------|
  | `MethodArgumentNotValidException`, `HandlerMethodValidationException`                                | `VALIDATION_FAILED` + `errors[]`                |
  | `HttpMessageNotReadableException`, `TypeMismatchException`, `MissingServletRequestParameterException` | `MALFORMED_REQUEST`                             |
  | `NoResourceFoundException`                                                                           | `NOT_FOUND`                                     |
  | `HttpRequestMethodNotSupportedException` / `HttpMediaTypeNotSupportedException`                      | `METHOD_NOT_ALLOWED` / `UNSUPPORTED_MEDIA_TYPE` |
  | anything else the base class handles                                                                 | 4xx → `MALFORMED_REQUEST`, 5xx → `INTERNAL_ERROR` (decision 9) |

- [x] `errors[]` holds `field`, `code` (the constraint's simple name, e.g. `NotNull`) and our Finnish `message`,
  and never the rejected value.
- [x] The catch-all `@ExceptionHandler(Exception.class)` returns 500 with "Odottamaton virhe. Virhetunnus: …".
- [x] Logging: DEBUG `request.rejected code=… path=…` for 4xx, ERROR `request.failed code=INTERNAL_ERROR` with the
  stack trace for 5xx. Found in the check: the base class also logs every 405 as a WARN
  (`o.s.web.servlet.PageNotFound`), so `logging.level.org.springframework.web.servlet.PageNotFound: error` keeps a
  4xx to one DEBUG line.
- [x] `spring.jackson.deserialization.fail-on-unknown-properties: true`. **Check** the property name for Spring
  Boot 4 and Jackson 3; the test below proves the behaviour either way.
- [x] `spring.mvc.problemdetails.enabled` stays off: our advice replaces it, and two
  `ResponseEntityExceptionHandler` beans would collide.
- [x] **Tests** (`@WebMvcTest` with a fixture controller in the test sources that has a POST with a validated
  record body, a `LocalDate` parameter and an endpoint that throws `RuntimeException("secret SQL …")`):
    - invalid body → 400 `VALIDATION_FAILED` with `errors[]`, and no rejected value anywhere in the body;
    - malformed JSON, an unknown enum value, an unknown field, `?date=abc` and a missing parameter → 400
      `MALFORMED_REQUEST`, and the body contains no `java.`, `com.pinkkila`, `exception` or `jackson`
      (case-insensitive);
    - the throwing endpoint → 500 with the generic detail only, no "secret", and `errorId` equal to the
      `X-Request-Id` header;
    - unknown path → 404, wrong method → 405 with `Allow`, wrong content type → 415;
    - for every case above: `Content-Type: application/problem+json`, `type` and `code` come from `ProblemType`,
      and `code` and `errorId` are **top-level** fields. That checks that Spring's `ProblemDetailJacksonMixin`
      flattens the properties under Jackson 3.

### Step 8 – Schema: `V1__schema.sql`

One migration with every table and constraint from the main plan:

| Table                 | Columns (besides `id bigint GENERATED ALWAYS AS IDENTITY`)                                                                                                        | Constraints                                                                                                                                                                                 |
|-----------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `cleaner`             | `first_name`, `last_name`, `home_lat`, `home_lon` (`double precision`), `work_start`, `work_end` (`time`), `max_minutes_per_day`                                  | `work_start < work_end`, `max_minutes_per_day BETWEEN 60 AND 600`                                                                                                                           |
| `cleaner_restriction` | `cleaner_id` (FK), `type`                                                                                                                                          | PK (`cleaner_id`, `type`), `type IN ('NO_DOGS','NO_CATS')`                                                                                                                                 |
| `customer`            | `first_name`, `last_name`, `street_address`, `postal_code`, `city`, `phone`, `lat`, `lon`, `key_handling`, `notes varchar(300)`                                    | `postal_code ~ '^[0-9]{5}$'`, `key_handling IN (…)`                                                                                                                                        |
| `customer_pet`        | `customer_id` (FK), `type`                                                                                                                                         | PK (`customer_id`, `type`), `type IN ('DOG','CAT')`                                                                                                                                        |
| `contract`            | `customer_id`, `regular_cleaner_id` (FKs), `frequency`, `first_visit_date`, `start_time`, `duration_minutes`                                                       | `frequency IN (…)`, `duration_minutes BETWEEN 30 AND 480`, `first_visit_date` on a weekday (`ISODOW` 1–5)                                                                                  |
| `visit`               | `contract_id`, `customer_id`, `assigned_cleaner_id`, `regular_cleaner_id` (FKs), `visit_date`, `start_time`, `duration_minutes`, `status`, `version`, `period`      | `status IN (…)`, `duration_minutes BETWEEN 30 AND 480`, `visit_date` on a weekday, `ex_visit_cleaner_overlap` as in the main plan; index on `visit_date`                                    |
| `absence`             | `cleaner_id` (FK), `start_date`, `end_date`, `type`, `created_at timestamptz`                                                                                      | `type IN (…)`, `end_date - start_date BETWEEN 0 AND 13`, `ex_absence_cleaner_overlap` as in the main plan                                                                                  |
| `change_event`        | `visit_id`, `absence_id` (nullable FKs), `type`, `actor`, `summary varchar(300)`, `created_at timestamptz`                                                           | at least one of `visit_id`/`absence_id` set, `type IN ('ABSENCE_REPORTED','VISIT_REASSIGNED','VISIT_RESCHEDULED','VISIT_CANCELLED')`                                                      |

- [x] Every table and constraint in the table above.
- [x] Everything is `NOT NULL` unless marked nullable.
- [x] `CREATE EXTENSION IF NOT EXISTS btree_gist;` comes first.
- [x] `period` is written as `GENERATED ALWAYS AS (…) STORED` explicitly. Postgres 18 makes new generated columns
  `VIRTUAL` by default, and the exclusion constraint needs a stored column.
- [x] `created_at` has no database default. It always comes from the injected `Clock` (CLAUDE.md), and a
  `DEFAULT now()` would make it easy to bypass.
- [x] The weekday checks. They aren't in the main plan's list; they are cheap "last line of defense" checks on a
  rule that `ScheduleRules` enforces anyway (no weekend work).
- [x] **Done when:** the context-load test migrates a fresh Postgres 18. (I'll also check whether Flyway warns
  about Postgres 18.)

### Step 9 – Aggregates and repositories

- [x] Records as in the main plan (`Cleaner`, `Customer`, `Contract`, `Visit`, `Absence`, `ChangeEvent`), with
  `AggregateReference` between aggregates, `@MappedCollection(idColumn = …)` for `CleanerRestriction` and
  `CustomerPet`, `@Version Integer version` on `Visit` (the first stored value is 0), and small `with…` methods
  instead of setters. `period` is not mapped.
- [x] Enums: `RestrictionType`, `PetType`, `KeyHandling`, `ContractFrequency`, `VisitStatus`, `AbsenceType`,
  `ChangeEventType`.
- [x] One `ListCrudRepository` per aggregate root, with no query methods yet.
- [x] **Tests** (`@DataJdbcTest` + Testcontainers via `@ServiceConnection`, with small test-data builders):
    - round trip with children (restrictions, pets);
    - a stale copy saved after an update → `OptimisticLockingFailureException`;
    - CHECK constraints reject bad data (e.g. a duration of 29 and of 481, `work_start >= work_end`, a 15-day
      absence, a change event with neither ID, a weekend visit);
    - visit exclusion constraint: an overlap for the same cleaner is rejected (SQLSTATE `23P01`, constraint
      `ex_visit_cleaner_overlap`); back-to-back visits, an overlap with another cleaner and an overlap with a
      cancelled visit are allowed;
    - absence exclusion constraint: an overlap is rejected; an adjacent range and the same range for another
      cleaner are allowed.

### Step 10 – Travel time and the hard rules (TDD)

In `scheduling`, pure Java with no Spring and no repositories. The tests come first:

- [x] `GeoPoint(lat, lon)`. `TravelTime.minutes(a, b)` = ⌈haversine km × 1.3 ÷ 25 km/h × 60⌉ + 10.
- [x] `ViolationCode`: all nine codes with their Finnish messages. `PET_RESTRICTION` takes its text from the
  restriction ("Ei koirakohteita" / "Ei kissakohteita"). `Violation(code, message)`.
- [x] `ScheduleRules.check(cleaner, proposed, otherVisitsThatDay, absences)` returns a `List<Violation>` in a
  fixed order (empty means allowed). The inputs are small records of their own (`CleanerProfile`, `PlannedVisit`
  with date, start, duration, location and pets), so the generator now, and the ranker and the services later,
  can all feed them.
- [x] The five hard rules:
    1. `CLEANER_ABSENT`: an absence covers the date (start and end inclusive).
    2. `OVERLAP`: for every other visit A that day, `A.end + travel(A, P) ≤ P.start` or
       `P.end + travel(P, A) ≤ A.start`. Checking every pair gives the same result as checking only the previous
       and next visits, because travel time obeys the triangle inequality and each leg adds its own 10-minute
       buffer. Checking all pairs is simpler to read and to test.
    3. `OUTSIDE_WORKING_HOURS`: a Saturday or Sunday, a start before `workStart` or an end after `workEnd`.
    4. `MAX_MINUTES_EXCEEDED`: visit minutes plus the travel between consecutive visits (sorted by start) is more
       than `maxMinutesPerDay`. The trip from home and back isn't counted.
    5. `PET_RESTRICTION`: `NO_DOGS` with a dog, `NO_CATS` with a cat.
- [x] **Tests** (parameterized, at the boundaries): back-to-back with exactly the travel time is allowed, a minute
  less is `OVERLAP`; a start exactly at `workStart` and an end exactly at `workEnd` are allowed, a minute over is
  not; Saturday and Sunday; the main plan's working-time case (travel between visits counts, the trip from home
  doesn't); `NO_CATS` with a dog is allowed; absences that start or end on the date; several violations come in
  a fixed order.

### Step 11 – The demo data generator, reset and nightly job

Four commits:

- [x] 11a fixed tables (cleaners, postal areas, street and name lists, the scenario date)
- [x] 11b the contract planner (template days)
- [x] 11c visits and history
- [x] 11d reset, startup and job

**Structure:**

- `DemoDataPlanner` is pure (no Spring, no database). Given the scenario date and a fixed seed, it returns an
  in-memory `DemoData` (cleaners, customers, contracts, visits, linked by local keys).
- `DemoDataService` writes it through the repositories (cleaners → customers → contracts → visits, mapping the
  local keys to the generated IDs).
- The same date always gives exactly the same data, so tests and the scenario are reproducible.

**Calendar:**

- Scenario date = today on Monday–Friday, otherwise the next Monday. "Today" comes from the `Clock` in
  Europe/Helsinki (`shared.ClockConfig`, decision 16).
- Visits are generated from today − 6 weeks to today + 4 weeks.
- Week parity 0 is the scenario week. A `BIWEEKLY` contract recurs on one weekday in one parity, a `WEEKLY` one on
  the same weekday and time in both. `firstVisitDate` is the first occurrence inside the window.
- So the schedule is a two-week template of 10 template days (weekday × parity).

**The scenario day** (the scenario weekday in parity 0) is hand-written for all 7 cleaners, and all of its
contracts are `BIWEEKLY`:

- Aino has four short visits close together that pass her own rules (about 390 min of visits + about 45 min of
  travel ≤ 450), and at least one of them is `AT_OFFICE`.
- Every other cleaner has at least two visits.
- The layout is aimed at the four branches: the cleaner closest to the dog customer has `NO_DOGS`; one cleaner
  near visit 3 would go over their maximum minutes; at the time of visit 4 everyone is busy or blocked; and the
  intended best substitute for visit 1 has done that customer's visit before (fixed history, below).
- `DemoScenarioTests` (milestone 2) proves the branches through the substitutes endpoint, and the layout is tuned
  there if needed.

**The other 9 template days** are generated. For each cleaner:

- Customers are placed in the cleaner's home postal areas (area centre + jitter), so travel stays short.
- The first slot of a day may hold a `WEEKLY` contract, so both parities can then be filled after it. The scenario
  weekday has no `WEEKLY` contracts.
- Next, `BIWEEKLY` visits are added in time order: the next start is the previous end + travel, rounded up to 15
  minutes, and durations are 90–180 min (about 135 on average).
- Every placement must pass `ScheduleRules` against the template day built so far (a `WEEKLY` one against both
  parities). Otherwise it is skipped.
- A cleaner's day stops at its target count (full-time 2–3, part-time 1–2) or when nothing fits.
- A cleaner is never the regular cleaner of a customer whose pets conflict with their restriction.

**Targets:** 7 cleaners (five at 450 min, two at 300; working hours between 7:30 and 16:30), about 120
customers, about 80 % `BIWEEKLY`, about 72 visits a week (about 720 in all) and a load of about 73 %.

**History:**

- About 5 % of past visits get another assigned cleaner, but only if `ScheduleRules` accepts the visit on that
  cleaner's actual day.
- On top of that, the fixed history for scenario visit 1 is added.

**Fictional data:**

- Name lists of common Finnish first and last names.
- Street names that are obviously fictional (prefixes like Esimerkki-, Demo-, Kuvitelma-), so a real postal code
  and a street name never form a real address.
- Real postal areas in Helsinki, Espoo and Vantaa, with approximate centre coordinates checked once on a map.
- Phone numbers like `040 000 0123`, short generic notes and no email (decision 3).

**Reset and schedule:**

- `DemoDataService.reset(trigger)` runs in one transaction: `TRUNCATE` of every table, listed explicitly and
  **without** `RESTART IDENTITY`, then the plan is written. Then it logs
  `demo.reset trigger=… cleaners=7 customers=… visits=…`.
- `TRUNCATE` takes an exclusive lock, so a request that arrives during a reset waits and then sees either the old
  data or the new, never half of it.
- On startup, an `ApplicationReadyEvent` listener runs `reset("startup")`.
- `DemoResetJob` runs `@Scheduled(cron = "0 0 0 * * *", zone = "Europe/Helsinki")`, at midnight. It and
  `@EnableScheduling` exist only when `app.demo.nightly-reset.enabled=true` (prod), so tests never run it.

**Tests:**

- [x] Unit tests (no database):
    - the scenario date for each day of the week;
    - the planner's template days all pass `ScheduleRules`;
    - the same date gives the same data.
- [x] Testcontainers, parameterized over a whole week (clock on Monday … Sunday):
    - the reset breaks no constraint;
    - the counts are inside the target ranges (customers, `BIWEEKLY` share, visits a week, about 5 % past
      substitutes, load 65–80 %);
    - `ScheduleRules` accepts every visit for its assigned cleaner against the rest of that cleaner's day;
    - on the scenario date, Aino has four visits, one of them `AT_OFFICE`, and every other cleaner has at least
      two.
- [x] A second reset gives only IDs larger than the first one's (no `RESTART IDENTITY`; the HTTP 404 test is in
  milestone 2).
- [x] Job: no `DemoResetJob` bean by default; with the property on, the bean exists and calls `reset("nightly")`.

### Step 12 – Day board API and the scenario date

- [x] `dayboard.DayBoardQuery`: **one** SQL query through `JdbcClient` with named parameters, mapped to
  `DayBoardRow` and grouped per cleaner in Java, for example:

  ```sql
  SELECT c.id, c.first_name, (a.id IS NOT NULL) AS absent,
         v.id AS visit_id, v.start_time, v.duration_minutes, v.status,
         (v.assigned_cleaner_id <> v.regular_cleaner_id) AS substitute,
         cu.first_name AS customer_first_name, cu.last_name AS customer_last_name,
         ARRAY(SELECT p.type FROM customer_pet p WHERE p.customer_id = cu.id ORDER BY p.type) AS pets
  FROM cleaner c
  LEFT JOIN absence a  ON a.cleaner_id = c.id AND :date BETWEEN a.start_date AND a.end_date
  LEFT JOIN visit v    ON v.assigned_cleaner_id = c.id AND v.visit_date = :date
  LEFT JOIN customer cu ON cu.id = v.customer_id
  ORDER BY c.first_name, c.id, v.start_time
  ```

  The absence join can't duplicate rows: the exclusion constraint allows at most one absence per cleaner and day.
- [x] `GET /api/day?date=YYYY-MM-DD` returns DTO records only, roughly:
  `{ date, cleaners: [{ id, firstName, absent, visits: [{ id, startTime, endTime, status, substitute,
  customer: { firstName, lastName, pets } }] }] }`.
  The absence type is not in the DTO at all, so it can't leak. Milestone 2 adds what the visit dialog needs
  (`version`, address, key handling, notes).
- [x] `GET /api/demo/scenario` → `{ cleanerId, cleanerFirstName, date }` (decision 5).
- [x] **Tests:**
    - `@DataJdbcTest` for the query with a small hand-made fixture: an absent cleaner, a cleaner without visits,
      visits on other dates left out, a cancelled visit included with its status, the sort order, the substitute
      flag and pets;
    - `@SpringBootTest` + MockMvc with a fixed clock: the scenario date returns 7 cleaners and Aino's four visits,
      with one `startTime` asserted exactly as an `HH:mm` string, e.g. `"08:30"` (decision 8);
      `?date=abc` → 400 `MALFORMED_REQUEST`; a weekend date returns the cleaners without visits; with the clock on
      a Saturday, the scenario date is the next Monday.

### Step 13 – Frontend: API layer, dates and URL state

- [x] `src/api/schemas.ts` (Zod 4): `ProblemDetail`, `DayBoard`, `Scenario`.
- [x] `src/api/client.ts`: `apiFetch(path, schema, init?)`.
    - An error response: parse the body with the ProblemDetail schema and throw `ApiError` (status, code, detail,
      errorId, errors).
    - A non-JSON error body (e.g. a 502 page from Caddy while the app restarts) → `ApiError` with a generic code.
    - A network failure → `NETWORK_ERROR`.
    - A 200 that doesn't match its schema → `INVALID_RESPONSE`.
- [x] `src/lib/errors.ts`: every backend `code`, plus the two frontend-only codes, → a Finnish message.
- [x] `src/lib/dates.ts`:
    - `parseIsoDate` by hand (regex + range check);
    - `addDays` with `Date.UTC` arithmetic;
    - `isWeekend`;
    - `formatDay` ("ma 30.11.2026") and `formatTime` ("8.30") with `Intl.DateTimeFormat('fi-FI', { …, timeZone:
      'UTC' })` on a UTC-built date. A string is never parsed with `new Date(string)`.
- [x] `src/lib/url-state.ts`: reads `?date=`. A missing or invalid value falls back to the scenario date. Changing
  the date uses `replaceState`. `view=log` and the dialog entries come in milestones 2–3.
- [x] TanStack Query: a `QueryClientProvider`, `useScenario()` and `useDayBoard(date)`. 4xx errors are not
  retried; network errors and 5xx are retried once.
- [x] **Vitest:** ProblemDetail parsing (including `errors[]` and `errorId`), the non-JSON and invalid-response
  cases, a message for every code, the date helpers (month and year boundaries, invalid input such as
  `2026-02-30`) and the URL state fallback.

### Step 14 – The read-only board

- [x] shadcn components with `--dry-run` first (`badge`, `skeleton`, `alert`). I'll ask before installing any npm
  package the plan doesn't list.
- [x] Header "Työnjohto (demo)". Date navigation: previous, the formatted day with the native date input, next.
  The date goes into the URL.
- [x] **Desktop (`md:`, 768 px and wider):**
    - a CSS grid from 7:00 to 18:00 with 5-minute columns and hour labels;
    - a row per cleaner with a "Poissa" badge when absent;
    - visit blocks placed from `startTime` and `endTime`, parsed by hand into minutes, with the time, the
      customer's last name and the badges.
- [x] **Phone (narrower than 768 px):** one compact list per cleaner ("8.30–10.30 Virtanen Avoin"). The open
  visits panel comes in milestone 2.
- [x] **Badges:** "Avoin", "Tuuraaja" and "Peruttu" (faded) as text, with colour only repeating them
  (decision 14). The badge mapping is a plain function with a Vitest test, because only "Tuuraaja" can be seen in
  the browser in milestone 1.
- [x] **States:** skeletons while loading, "Ei käyntejä tälle päivälle.", "Viikonloppuna ei ole käyntejä.", and an
  error box with the code's message, "Yritä uudelleen" and, for a 500, "Virhetunnus: …".
- [x] The visit blocks aren't clickable yet; the visit dialog comes in milestone 2.
- [x] **Done when:** I check by hand in the browser at 375 px and at desktop width, on the scenario date, a past
  day (with substitute visits), an empty day and a weekend.

### Step 15 – Redeploy and verify milestone 1

- [x] Merge to `main` → CI publishes the image → pull and `up -d` on the server.
- [x] Check on a phone and in a private window:
    - the board for today in both layouts;
    - HTTPS and the headers;
    - a clean browser console, so the CSP blocks nothing;
    - `/api/day?date=abc` returns a ProblemDetail with an `errorId`. A 4xx isn't logged in prod (DEBUG); a 5xx's
      `errorId` is on its ERROR line in `docker compose logs app`, which `GlobalExceptionHandlerTests` checks;
    - the same log shows that the `prod` profile is active (decision 4).
- [x] Then the "Done when" list at the top holds.

---

## Handed over to milestone 2

- The domain exceptions and their handlers: `NotFoundException`, `VersionConflictException`
  (+ `OptimisticLockingFailureException`), `RuleViolationException` (422 with `violations[]`) and
  `AbsenceAlreadyExistsException`.
- The `DataIntegrityViolationException` mapping by constraint name. Reading `PSQLException` needs the
  `postgresql` driver as `implementation` instead of `runtimeOnly`, which is a scope change, not a new dependency.
- The action checks of `ScheduleRules` (`DATE_IN_PAST`, `VISIT_CANCELLED`, `NO_SUBSTITUTE_NEEDED`,
  `INVALID_ABSENCE_RANGE`).
- `state` in `/api/demo/scenario`, the visit fields for the dialog, `DemoScenarioTests`, and the history entries
  for the dialog in the URL state.

## Things to check while implementing

- [x] The Spring Boot 4 test-slice annotations (`@DataJdbcTest`, `@WebMvcTest`) moved to per-module packages, so
  I'll check the imports against the current docs.
- [x] That Jackson 3 really renders the ProblemDetail properties top-level (step 7 asserts it).
- [x] The Boot 4 property name for `fail-on-unknown-properties` (step 7).
- [x] Whether Flyway supports Postgres 18 without warnings (step 8).
- [x] Whether the `node:26` image ships Corepack (step 3).
- [x] That the IntelliJ run configuration's working directory is `backend/`, so Spring Boot finds
  `backend/compose.yaml` (step 1).
- [x] If the generator's targets and the scenario layout ever clash, the rules win: the test fails, and the
  generator is never bent to break a rule.
