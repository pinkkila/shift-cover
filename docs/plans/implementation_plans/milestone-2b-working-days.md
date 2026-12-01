# Implementation plan: Milestone 2b – Realistic working days

Status: **approved** (2026-12-01). The source of truth stays `docs/plans/main-plan.md`. This file only breaks the
step between milestones 2 and 3 into small steps that can each be reviewed on their own. If the two ever disagree,
the main plan wins and this file is corrected.

## Goal

The demo's working days follow the working facts adopted as the demo's assumptions: weekdays 8–17, about two
visits a day, and a 30-minute break between two visits. A calendar is regular customers, filled with one-off
cleanings as needed; the free time is room for one-off cleanings and tuuraus. When any cleaner is absent, most of
their visits then get a tuuraaja, often more than one, so the ranking shows. Aino's scenario keeps all four
branches, including "nobody".

**Why:** trying the deployed milestone 2 off-script, "Yksikään siivooja ei voi tuurata tätä käyntiä." was the
usual answer. Measured on 2026-12-01 with every cleaner absent on every weekday of the next four weeks (296
visits): only 14 % had a tuuraaja and 3 % had two or more options. `OVERLAP` blocked 94 % of the candidate checks
and `MAX_MINUTES_EXCEEDED` 67 %. The generator packed every day from the morning, as full as the rules allowed, so
an open morning visit found everyone busy. The main plan's 73 % load was meant as slack, but the shape of the days
matters more than the total.

**Done when**

- [ ] `./gradlew test` and `pnpm lint && pnpm typecheck && pnpm test && pnpm build` pass locally and in CI.
- [x] `SubstituteAvailabilityTests` passes: 75–90 % of an absent cleaner's visits have a tuuraaja, and at least
  30 % have two or more.
- [x] `DemoScenarioTests` shows Aino's four branches in the reviewer's order.
- [ ] On the deployed demo, reporting some other cleaner absent usually gives ranked suggestions.

## In and out

**In:** the break rule, the cleaners' working hours, the generator's day shape, Aino's scenario day re-tuned to
them, and the tests and targets that pin all of it.

**Out:** no database migration (the exclusion constraint stays the safety net for real overlaps), no frontend
change (the timeline's 7–18 still fits 8–17), no new dependency. Visits once a month and one-off cleanings aren't
modelled; the README lists them as known simplifications.

## Decisions

All approved on 2026-12-01. Decision 6 was revised the same day in step 1, and decisions 4 and 5 in step 2.

| # | Decision | Why |
|---|----------|-----|
| 1 | The demo's assumptions: working hours sit between 8 and 17 on weekdays, a cleaner has about two regular visits a day, and the free time is room for one-off cleanings and tuuraus. | A real calendar isn't filled with regular customers; the room left is what makes tuuraus possible. With only 7 cleaners, the demo is a slice of a bigger company, so the room has to be in the data. |
| 2 | Between two visits a cleaner needs the travel time plus a **30-minute break**. It is part of `OVERLAP` ("Päällekkäin toisen käynnin kanssa (matka-aika ja tauko mukaan lukien)"), not a new code. The break isn't working time, so `maxMinutesPerDay` doesn't count it. One constant in `ScheduleRules`, which the generator uses too. | A break between visits is always reserved. Lunch isn't travel, so they add up. One code keeps the blocked list short: the supervisor needs "busy then", not which part of the gap was missing. Milestone 3's slot finder gets the break through the rules. |
| 3 | Working hours: the five full-timers 8–17 (450 min); Fanni 8–14 and Greta 11–17 (300 min). | Hours are agreed per person, inside 8–17. The two part-timers cover the morning and the afternoon, so one of them is often free when a visit opens, and `OUTSIDE_WORKING_HOURS` still fires on its own. |
| 4 | The generator: a full-timer has one weekday and a part-timer two without regular customers (part-timers have regular customers on three days), on a rota in `DemoTables` that gives every weekday at least one. On the other days, full-timers get two regular visits, a third on about 15 % of days; part-timers one, a second on about 30 %. A day's first visit starts in the first third of the working day (8.00–11.00 for a full-timer). After a visit comes the travel plus the break, rounded up to 15 minutes. About 80 % of the contracts stay `BIWEEKLY`. | A calendar is regular customers, filled with one-off cleanings as needed, so a day without regular customers is a normal calendar day, and it's where tuuraus fits. Part-timers with hours as they wish are the natural tuuraaja pool. That is about 1.5 regular visits a day; with the one-off cleanings, which aren't modelled, about two. The occasional third visit lets `MAX_MINUTES_EXCEEDED` fire on its own. **Revised in step 2:** the first version (two regular visits every day, no free days) gave a tuuraaja for only 6–15 % of visits, and lighter days alone (45–55 % load) 19–33 %. An open visit needs its tuuraaja free for about 3.5–4 hours around it, and every cleaner's first visit is in the morning, so only whole free days give the room. |
| 5 | The target, pinned by a pure test: with every cleaner absent in turn on every weekday of the next four weeks, 75–90 % of their visits have at least one tuuraaja and at least 30 % have two or more, and every hard rule still blocks someone somewhere. The generator is tuned only within decisions 1–4, never by loosening the rules. **Revised in step 2** from 60–80 % and 25 %, to what the realistic structure of decision 4 gives (84–89 % and 34–43 %). | The core feature works off-script, the ranking shows, and "nobody" stays a real case (10–25 %) that milestone 3's reschedule answers. Like the other demo targets, a range a test checks. Pushing the share under 80 % would only mean heavier days elsewhere: a third visit on 40 % of days barely moved it (82–86 %) and cut the two-or-more share to 15–28 %. |
| 6 | Aino's scenario day is re-tuned to the break and the new hours: four 90-minute visits and the four branches in the reviewer's order, but visits 3 and 4 swap places compared with decision 13 of milestone 2. Visit 3 now has nobody (it stays open), and visit 4 is the max-minutes branch: Carita is closer but would go over her 450 minutes, so Eero, farther away, takes it. | Her four visits make the busiest day in the demo on purpose, and the scenario is what a reviewer tries first. A full-timer reaches 450 working minutes only with a day of long visits, and with the travel and the break between every two visits, such a day can take one more visit only at its start or its end. A search over every own day of 2–3 visits (1.5–3 h each) confirmed it: the max-minutes branch can't be in the middle of the day, and Aino's third visit can't start before about 12.30. The reviewer's run now also ends on a success. |

## Step order

The rule and the hours come first, with the scenario day, because the new rule breaks today's hand-written day
(its visits are 15 minutes apart). Then the availability test and the generator. Each step is one commit that you
review before I go on, and after every step the relevant checks pass.

**Tracking:** tick a box when its item is done.

---

### Step 0 – Plans

- [x] This file, and the main plan: the assumptions, the break rule, the targets, the tests, this step in the
  milestones and the README's assumptions.

### Step 1 – The break rule and the working hours (TDD), with the scenario day re-tuned

- [x] **Tests first** (`ScheduleRulesTests`): with the travel plus exactly 30 minutes between two visits they fit,
  a minute less is `OVERLAP`, whichever comes first in the day; the break doesn't count towards
  `maxMinutesPerDay`. The existing boundary tests follow the new rule.
    - Three ranker fixtures got new times, keeping what each test is about: two had a visit too close before the
      one to fill, and the "one candidate per rule" test's max-minutes candidate would have overlapped too.
- [x] `ScheduleRules`: the break constant, `OVERLAP` with travel plus the break, the message of decision 2. The
  working minutes stay visit minutes plus travel.
- [x] `DemoTables`: the working hours of decision 3. `DemoTablesTests` checks the 8–17 window.
- [x] `DemoDataPlanner`: the next visit after the travel plus the break.
- [x] `ScenarioDay` re-tuned with a simulation of the rules first, as in milestone 2. `ScenarioDayTests` keep
  checking the branches in order, and `DemoScenarioTests` the new reasons of visit 1. The rules win: if no layout
  meets decision 6, I stop and ask.
    - No layout met the first version of decision 6, so I stopped and asked; decision 6 was revised (visits 3 and
      4 swap places).
    - Liisa's visit is 1.5 h instead of 2 h, which gives Aino's day the room it needs for the breaks. Carita has
      two long visits instead of three, so one scenario customer fewer. `DayBoardApiTests` follows Liisa's new
      time.
- [x] If the step moves the generated data out of `DemoDataServiceTests`' ranges, the ranges move to the main
  plan's new targets here; step 2 confirms them. Not needed: the data stayed inside the old ranges.

### Step 2 – Tuuraaja availability: the test, then the generator

- [x] `SubstituteAvailabilityTests` (pure, no Spring) of decision 5. First run against the generator as it is,
  and the result reported (before this milestone: 14 % and 3 %).
    - Against the generator after step 1: 8–12 % depending on the weekday. With the first version of decision 4:
      6–15 %. That is why decisions 4 and 5 were revised.
    - It runs for seven "todays", like the planner's tests, so every scenario weekday and both weekend cases are
      covered.
- [x] The generator of decision 4, tuned until the test passes: 84–89 % with a tuuraaja and 34–43 % with two or
  more. The weekly share went back up (`WEEKLY_SHARE` 0.8) to keep about 80 % of the contracts `BIWEEKLY`.
    - The rota is data in `DemoTables` (each cleaner's `daysWithoutRegularCustomers`), and `DemoTablesTests`
      checks it: one day for a full-timer, two for a part-timer, every weekday covered. `DemoDataPlannerTests`
      expects exactly the working template days.
- [x] `DemoDataServiceTests`' ranges (visits a week, load, customers) set to the measured result, and the main
  plan's numbers corrected to it: 84–92 customers, 51.5–54 visits a week and a load of about 0.5, so the ranges
  are 75–100, 45–60 and 0.45–0.60. The `BIWEEKLY` share (0.77–0.84) and the past visits by a substitute
  (5.5–5.7 %) stay inside their old ranges.

### Step 3 – Redeploy and verify

- [x] Merge to `main` → CI publishes the image → pull and `up -d` on the server.
- [x] Off-script: report another cleaner's absence; most of their visits get suggestions, often ranked.
- [x] Aino's scenario still goes as the script says, on a phone and on desktop.

---

## Handed over to milestone 3

- The slot finder gets the break through `ScheduleRules`, and its tests are written against the new day shape.

## Handed over to milestone 4

- A clearer empty row for a day without regular customers. On the desktop timeline the row is just empty, and on
  the phone list it says only "Ei käyntejä.": a reviewer may read either as missing data. Something like "Ei
  vakioasiakkaita – aikaa tuuraukselle", in both layouts, says it's room for tuuraus. The board only knows that the
  row is empty: the days without regular customers live in the demo generator, not in the database. So the
  simplest version shows the text for any cleaner who isn't absent and has no visits on a weekday; telling those
  days apart from, say, a day whose visits were all moved would need them stored.
