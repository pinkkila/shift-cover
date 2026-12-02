# Implementation plan: Milestone 4b – Layout and style polish

Status: **done** (2026-12-02). The source of truth stays `docs/plans/main-plan.md`. This file only
breaks the step between milestones 4 and 5 into small steps that can each be reviewed on their own. If the two ever
disagree, the main plan wins and this file is corrected.

## Goal

The demo looks finished and works the same on every screen a reviewer might use, before milestone 5 takes the
screenshots for the README. No dialog runs off a small phone, nothing important is cut off, and the eye goes first to
what needs action: the open visits.

**Why:** a review of the finished milestone 4, with screenshots at 375, 768, 900, 1100 and 1440 px and measurements
in the browser, found these on 2026-12-01:

- At 375 × 548 (a small iPhone with Safari's bars showing) the absence dialog runs from −44 px to 592 px: its title
  and "Peruuta" can't be reached.
- "Etsi tuuraaja" has no border: `buttonVariants()` without `cn()` keeps both `border-transparent` and
  `border-border`, and the transparent one wins.
- On a phone the visit sheet's "Sulje" bar floats in the middle of a short sheet, and the × (28 px) scrolls away with
  a long one.
- The visit dialog's focus lands on the move form's date input, because the controls above it are still loading
  when it opens; the absence dialog's on "Alkaen" for the same reason.
- On the timeline the "Avoin" badge cuts the time of exactly the visits that matter ("8.00–9.…" at 1440 px).
- The board stresses the wrong thing: "Poissa" is the heaviest element, open visits look like the others, and two
  equal primary buttons compete on the first screen.
- Smaller ones: the header is not aligned with the page, the hint wraps at two thirds of a phone's width, the change
  log squeezes its summary into a narrow column on a phone, links look like plain text, the visit dialog's headings
  are the size of its body text, a past day looks editable, and the theme is the library's grey default.

**Done when**

- [x] `pnpm lint && pnpm typecheck && pnpm test && pnpm build` pass, and `pnpm test:e2e` passes in both projects.
- [x] At 375 × 548, 375 × 667, 768, 1100 and 1440 px, every dialog shows its title, its × and its footer without
  scrolling, and only its body scrolls. Nothing scrolls sideways, and below 768 px every touch target, the × too, is
  at least 44 px high.
- [x] On the timeline every visit's time can be read in full from 1024 px up.
- [x] Open visits are the first thing the eye finds on the board, in both layouts.

## In and out

**In:** the layouts and styles of the frontend: the shadcn components' sizes and dialog layout, the board, the
dialogs, Muutosloki, the theme's colours and `index.css`.

**Out:** no backend change, no new dependency, no new feature. The texts stay as they are, apart from the past-day
line (decision 5).

## Decisions

Decisions 1–7 approved on 2026-12-01, decision 8 on 2026-12-02 in step 5, decision 6's colour picked on
2026-12-02 in step 8, decision 9 on 2026-12-02 after the first redeploy, decision 10 on 2026-12-02 after step 10,
its revision and decision 11 on 2026-12-02 after step 11, and decision 12 on 2026-12-02 after step 13.

| # | Decision | Why |
|---|----------|-----|
| 1 | **The touch height lives in the components.** `Button` (the default and icon sizes), `Input` and `NativeSelect` are 44 px high below 768 px and 32 px from 768 px. The three `TOUCH` constants and the inline `h-11 md:h-8` classes go. | The plan's 44 px rule then holds for every new control by default; a forgotten class would quietly make a 32 px target on a phone. The shadcn components are our own copies, made to be edited. |
| 2 | **One dialog layout:** a header, a body and a footer, and only the body scrolls. Every dialog is at most the screen's height, and its × stays in place, 44 px on a phone. The visit dialog stays a full-height sheet on a phone (the main plan), with its footer at the bottom of the screen; the message dialog, which is short, is a centred dialog on every width. | The absence dialog then can't run off a small phone, and on iOS, which has no Back button, a long sheet can be closed without scrolling to its end. Fixing it in `dialog.tsx` fixes every dialog at once. |
| 3 | **Where the focus starts:** the visit dialog focuses the dialog itself; the absence dialog its first field. | The WAI-ARIA authoring practices advise focusing the start of a long dialog, so a screen reader reads the title and Tab goes to the first action. A form dialog starts at its first field. Neither then depends on what has loaded. |
| 4 | **The board's emphasis:** on the timeline a visit's badge gets a line of its own under the name, so the time is never cut. Open visits get a red-tinted border and background, in both layouts. "Poissa" becomes an outline badge, and "Ilmoita poissaolo" an outline button. On the phone list a cleaner's name is a shaded band above their visits. | The open visits are the supervisor's work, so they lead; the label stays the information and the colour only repeats it (the main plan). A row with a badge grows from about 56 to 72 px, which also marks it. With one primary button, the first screen points at the hint's "Aloita esimerkki". **Revised by decision 10:** "Poissa" is a grey filled badge and "Ilmoita poissaolo" a primary button again. |
| 5 | **A past day says so on the board:** "Mennyttä päivää ei voi muuttaa." next to the date, the same sentence as in the visit dialog. | Today a past day looks editable until a visit is opened. |
| 6 | **One accent colour** for primary buttons, links, the active view and the focus ring; red stays for errors. It is picked in step 8 from screenshots of two or three calm options, never a real company's colours. **Picked in step 8:** petrol, `oklch(0.5 0.09 200)` (white text 5.5:1), over blue and indigo. | The grey default reads as an unstyled template. One colour is enough to give the demo its own look without competing with the status colours. |
| 7 | **`index.css` keeps only what is used:** the sidebar, chart and `.dark` tokens go, but `@custom-variant dark` stays. | Without that line, Tailwind's `dark:` classes would follow the operating system's dark mode, and the shadcn components, which use them, would turn partly dark on a light page. |
| 8 | **The timeline runs 8–17, not 7–18** (a change to the main plan). | Found in step 5: with the badge on its own line, a 90-minute visit's time was still cut by up to 10 px at 1024 px (a 74 px block). Every cleaner's hours sit within 8–17 and `ScheduleRules` rejects a visit outside them (`OUTSIDE_WORKING_HOURS`), so 7–8 and 17–18 were always empty, about 18 % of the width. Without them each hour is about 22 % wider, enough for the time at every width. |
| 9 | **Tuuraajat first in the visit dialog** (a change to the main plan). The visit's details sit in a muted box, the suggestions in a framed list, and only the top suggestion's "Valitse" is a primary button; the others are outline. Each heading sits tight with its helper line, with more space between the zones than inside them. When the dialog has Tuuraajat, Siirrä toiseen aikaan is one collapsed row, one tap away, and it opens by itself when nobody can substitute. Without Tuuraajat it is open as before. | Your review of the redeployed demo: the sections ran together (the same spacing, the same thin line between every part, the helper lines in the same grey as the reasons), and in an open visit's dialog Siirrä took 45 % of the height and 9 of the 13 controls, Tuuraajat 37 % and 3. For an open visit the task is the tuuraaja and moving is the fallback, so the fallback shouldn't look like the task. When nobody can substitute, moving is the answer, so it opens. For an ordinary visit moving is the only action (the normal workflow), so nothing changes there. One primary "Valitse" lets the ranking point at one action. |
| 10 | **The board's colours, after a second look** (decision 4 revised). The open visits panel's rows get the open visits' light red, and "Etsi tuuraaja" is a filled petrol button. "Poissa" is a grey filled badge (`secondary`). "Ilmoita poissaolo" is a primary button again. "Ei sovittuja käyntejä." is centred in an empty timeline row, on a background so the hour lines don't run through it. | Your review after step 10: the panel and the open blocks are the same work, but only the blocks looked urgent. Red says the state and petrol the action, as elsewhere in the app; a red button already means a destructive action ("Peru käynti", "Nollaa demo"), so "Etsi tuuraaja" isn't red. The white outline "Poissa" looked empty, almost like a button; a grey fill reads as a status and stays quieter than the red it causes. "Ilmoita poissaolo" is the app's main action in real use. The first screen then has two primary buttons until the example starts, which is accepted: both open the same dialog, the hint says which to press, and "Aloita esimerkki" goes away once the example has started. At the left edge the empty row's text read like a stray label; centred, it reads as the row's empty state. **Revised in step 12:** the panel's rows are white again, because the red tint didn't look right and the filled petrol "Etsi tuuraaja" already gives the panel its weight. "Aloita esimerkki" is an outline button with a petrol border and petrol text: it is a guide to the demo, not one of the app's actions, so the first screen's only filled button is "Ilmoita poissaolo", and the two primary buttons accepted above are gone. |
| 11 | **"Uuden ajan käynnin hoitaa vakiosiivooja <nimi>." for every visit** (a change to the main plan), not only for an open visit or one with a tuuraaja. `movesBackToVakiosiivooja()` and its unit test go, because the rule they pinned is dropped on purpose. | Your review after step 11: without the line, moving an ordinary visit is confusing. It is true for every visit: the suggested times are always the vakiosiivooja's free times (`ScheduleQuery.forMove` reads the visit's `regularCleanerId`), and a move always gives the visit back to them (`VisitService.reschedule`), also for a time of one's own. So the line says who comes at the new time and whose times the buttons are. |
| 12 | **The move form on an iPhone, and a coloured "Siirrä".** Below 640 px Päivämäärä and Aloitusaika get a row each, at full width; from 640 px they stay side by side. "Siirrä" is a petrol outline button, like "Aloita esimerkki", and that style becomes a button variant instead of the same classes in two places. | Found in step 13 on a real iPhone (430 px wide): the two empty fields overlapped and the right one ran off the screen, about 214 px each in a column of about 193 px. On an iPhone every browser is WebKit, which draws date and time fields as native iOS controls with a minimum width of their own; Chromium, used on the desktop and by the E2E tests, doesn't. The iOS 27 simulator (Finnish, also with the largest text size, also against the deployed site) drew them side by side at about 174 px, so the cause couldn't be reproduced; the likely difference is the iOS version. A row each gives every field at least 343 px on any phone, which doesn't depend on that minimum, where CSS that changes how iOS sizes its controls couldn't be checked. "Siirrä" is an outline, not filled: the suggested times are the quick way to move, the form the fallback, and a filled button would pull the eye to it and compete with the top "Valitse". |

## Step order

The touch height comes first, because every later step touches the same controls. Then the small fixes, the dialogs
(layout, then focus), the board, the narrow layouts, the headings and the past day, and the colour last, on the
finished layout. Steps 10–12 and 14 came from your reviews of the redeployed demo (decisions 9–12), and steps 13
and 15 redeploy it. Each step is one commit that you review before I go on. After every step the frontend checks pass
and its screenshots are compared before and after; `pnpm test:e2e` runs after steps 3–5 and at the end.

**Tracking:** tick a box when its item is done.

---

### Step 0 – Plans

- [x] This file, and the main plan: this step in the milestones, and the past-day line (decision 5).

### Step 1 – The touch height in the components

- [x] Decision 1 in `button.tsx`, `input.tsx` and `native-select.tsx`; the constants and inline classes removed.
- [x] The date nav at the same height as the buttons next to it (36 px → 32 px from 768 px).
- [x] **Done when:** below 768 px every control is still 44 px high, and from 768 px the board's toolbar is one
  height.

### Step 2 – Five small fixes

- [x] "Etsi tuuraaja" through `cn()`, so it has its border.
- [x] The header's content in the same `max-w-7xl` container as the page.
- [x] Alert text no longer balanced line by line, so the hint uses a phone's whole width.
- [x] "Näytä päivä" underlined, since a phone has no hover.
- [x] The date picker shows keyboard focus: its input is invisible, so the label around it shows the ring.

### Step 3 – One dialog layout

- [x] Decision 2 in `dialog.tsx`: a body part, the height cap and the × that stays.
- [x] The visit, absence and message dialogs use it; `sheet.ts` keeps only the visit sheet's own classes.
- [x] **Done when:** at 375 × 548 the absence dialog shows its title and both buttons; on a phone the visit sheet's
  footer is at the bottom of the screen, short or long, and its × stays visible while the body scrolls.

### Step 4 – Where the focus starts

- [x] Decision 3, with Base UI's `initialFocus` checked in the current docs first.
- [x] **Done when:** opening either dialog leaves no focus ring in the middle of it, however fast its parts load.

### Step 5 – The board's emphasis

- [x] Decision 4 on the timeline, the phone list and the panel.
- [x] Decision 8: the timeline 8–17, with the main plan and the timeline tests.
- [x] **Done when:** every visit's time reads in full from 1024 px, and the screenshots put the open visits first.

### Step 6 – Narrow layouts

- [x] Muutosloki on a phone: the time and "Näytä päivä" on the first line, the summary below.
- [x] Between 768 and 1023 px, Avoimet käynnit in two columns.

### Step 7 – Headings and the past day

- [x] The visit dialog's title a size larger, and its section headings semibold.
- [x] A line under every dialog's header, like the one above its footer, so a scrolled body doesn't slide straight
  under the title.
- [x] Decision 5.

### Step 8 – The accent colour and `index.css`

- [x] Screenshots of two or three options; the chosen one in `index.css` (decision 6).
- [x] The unused tokens removed (decision 7).

### Step 9 – Redeploy and verify

- [x] Merge to `main` → CI publishes the image → pull and `up -d` on the server.
- [x] Both flows on a real phone and on desktop, and the console clean. Your review of it led to decisions 9–12
  and steps 10–15.

### Step 10 – Tuuraajat first in the visit dialog

- [x] The main plan's visit dialog: the sketch and the rule (decision 9).
- [x] The visit's details in a muted box; each heading tight with its helper line, and more space between the zones
  than inside them.
- [x] Tuuraajat in a framed list, with only the top suggestion's "Valitse" primary.
- [x] Siirrä toiseen aikaan as one collapsed row when the dialog has Tuuraajat, opening by itself when nobody can
  substitute; open as before without Tuuraajat.
- [x] **Done when:** in an open visit's dialog, on a phone and on desktop, Tuuraajat clearly outweighs Siirrä
  (measured); the scenario's visit that nobody can take opens Siirrä by itself; an ordinary visit's dialog still
  shows the move at once; and `pnpm test:e2e` passes.

### Step 11 – The board's colours, after a second look

- [x] The open visits panel's rows in the open visits' light red, and "Etsi tuuraaja" a filled petrol button.
- [x] "Poissa" a grey filled badge.
- [x] Found in the step: the badges' grey (`--secondary`) a step darker, 0.97 → 0.92, because on the phone list's
  grey name bar the grey "Poissa" almost disappeared. Only the "Poissa" and "Tuuraaja" badges use it.
- [x] "Ilmoita poissaolo" a primary button.
- [x] "Ei sovittuja käyntejä." centred in an empty timeline row, on a background so the hour lines don't run through
  it.
- [x] **Done when:** at 375, 900 and 1440 px the panel and the open blocks share the same red, each with a petrol
  action, and `pnpm test:e2e` passes.

### Step 12 – A white panel, a guide's button and the vakiosiivooja's line

- [x] The plans: decision 10 revised, decision 11, and the main plan's rule for the line.
- [x] The open visits panel's rows white again; "Etsi tuuraaja" stays a filled petrol button.
- [x] "Aloita esimerkki" an outline button with a petrol border and petrol text.
- [x] "Uuden ajan käynnin hoitaa vakiosiivooja <nimi>." in every visit's move section, and
  `movesBackToVakiosiivooja()` with its unit test removed.
- [x] **Done when:** the first screen's only filled button is "Ilmoita poissaolo", an ordinary visit's dialog shows
  the line, and the checks and `pnpm test:e2e` pass.

### Step 13 – Redeploy and verify

- [x] Merge to `main` → CI publishes the image → pull and `up -d` on the server.
- [x] Both flows on a real phone and on desktop, and the console clean.
  On an iPhone the move form's fields overlapped (decision 12, step 14).

### Step 14 – The move form on an iPhone, and a coloured "Siirrä"

- [x] Päivämäärä and Aloitusaika a row each below 640 px, side by side from 640 px.
- [x] A petrol outline button variant in `button.tsx`, used by "Aloita esimerkki" and "Siirrä".
- [x] **Done when:** at 375 px each field has the full width and at 640 px they sit side by side, the hint's button
  looks as before, and the checks and `pnpm test:e2e` pass.

### Step 15 – Redeploy and verify

- [x] Merge to `main` → CI publishes the image → pull and `up -d` on the server.
- [x] Both flows on your iPhone and on desktop, the move form's fields included, and the console clean.
