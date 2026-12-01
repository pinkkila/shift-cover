import { parseIsoDate } from "@/lib/dates"

// The board's state lives in the URL, so a reload keeps the day and an open dialog, and the phone's Back button
// closes a dialog instead of leaving the demo. These functions are pure: they read a URL and `history.state` and
// return the history steps to take. `use-url-state.ts` applies them.

/**
 * An open dialog: `?visit=41`, `?dialog=absence`, `?dialog=example` (the absence dialog filled in for the example),
 * `?dialog=message` after a change, or `?dialog=reset` (the "Nollaa demo" confirmation).
 */
export type Dialog =
  | { kind: "visit"; visitId: number }
  | { kind: "absence" }
  | { kind: "example" }
  | { kind: "message" }
  | { kind: "reset" }

/** Päivänäkymä, or Muutosloki with `?view=log`. */
export type View = "board" | "log"

export type UrlState = {
  /** `?date=` if it is a real ISO date, otherwise null (the board then opens on the scenario date). */
  date: string | null
  view: View
  dialog: Dialog | null
}

export type HistoryStep =
  | { kind: "push"; url: string; state: unknown }
  | { kind: "replace"; url: string; state: unknown }
  | { kind: "back" }

/**
 * The `history.state` of an entry the app pushed for a dialog. Only such an entry has the board under it, so only
 * it can be closed with `history.back()`. The state survives a reload.
 */
export const DIALOG_ENTRY = { shiftCoverDialog: true } as const

const VISIT_ID = /^[1-9]\d{0,14}$/
const DIALOG_PARAMS = ["visit", "dialog"]

export function readUrlState(search: string): UrlState {
  const params = new URLSearchParams(search)
  const date = params.get("date")
  return {
    date: date !== null && parseIsoDate(date) !== null ? date : null,
    view: viewFrom(params),
    dialog: dialogFrom(params),
  }
}

/** Anything but `log` is the board, so an unknown view never leaves the page empty. */
function viewFrom(params: URLSearchParams): View {
  return params.get("view") === "log" ? "log" : "board"
}

function dialogFrom(params: URLSearchParams): Dialog | null {
  // "Nollaa demo" is in the header, so its confirmation opens on either view.
  if (params.get("dialog") === "reset") {
    return { kind: "reset" }
  }
  // The other dialogs belong to the board: in Muutosloki their parameters open nothing, and are dropped.
  if (viewFrom(params) === "log") {
    return null
  }
  const visit = params.get("visit")
  if (visit !== null && VISIT_ID.test(visit)) {
    return { kind: "visit", visitId: Number(visit) }
  }
  switch (params.get("dialog")) {
    case "absence":
      return { kind: "absence" }
    case "example":
      return { kind: "example" }
    case "message":
      return { kind: "message" }
    default:
      return null
  }
}

export function isDialogEntry(state: unknown): boolean {
  return (
    typeof state === "object" &&
    state !== null &&
    (state as Record<string, unknown>).shiftCoverDialog === true
  )
}

/** The URL of a view, keeping the board's date; the dialogs belong to the board, so they are left out. */
export function viewUrl(href: string, view: View): string {
  return withParams(href, {
    view: view === "log" ? "log" : null,
    visit: null,
    dialog: null,
  })
}

/**
 * Switching the view pushes an entry, so Back returns to the view before (decision 13 of milestone 3). The view
 * already shown needs no step.
 */
export function showView(href: string, view: View): HistoryStep | null {
  if (viewFrom(new URL(href).searchParams) === view) {
    return null
  }
  return { kind: "push", url: viewUrl(href, view), state: null }
}

/** The URL of the board on a date, for Muutosloki's "Näytä päivä". */
export function dayUrl(href: string, date: string): string {
  return withParams(viewUrl(href, "board"), { date })
}

/** "Näytä päivä" pushes the board on that date, so Back returns to the log. */
export function showDay(href: string, date: string): HistoryStep {
  return { kind: "push", url: dayUrl(href, date), state: null }
}

/** Changing the date replaces the entry, so Back doesn't step through every day viewed. */
export function changeDate(
  href: string,
  state: unknown,
  date: string
): HistoryStep {
  return { kind: "replace", url: withParams(href, { date }), state }
}

/**
 * Opens a visit's dialog. The date is replaced first, like any date change, so the visit is on the board behind
 * the dialog (also when it was opened from the panel for another day) and Back from the dialog stays on that day.
 */
export function openVisit(
  href: string,
  state: unknown,
  visitId: number,
  date: string
): HistoryStep[] {
  return pushOnDate(href, state, date, { visit: String(visitId) })
}

export function openAbsenceDialog(href: string): HistoryStep {
  return pushDialog(href, "absence")
}

/** "Nollaa demo" asks first. Its confirmation opens on the view where the button was pressed, the board or the log. */
export function openResetDialog(href: string): HistoryStep {
  return pushDialog(href, "reset")
}

function pushDialog(href: string, dialog: string): HistoryStep {
  return {
    kind: "push",
    url: withParams(href, { dialog, visit: null }),
    state: DIALOG_ENTRY,
  }
}

/**
 * "Aloita esimerkki": the board moves to the scenario date first, so the visits that turn "Avoin" are behind the
 * dialog, and then the absence dialog filled in for the example is pushed. Being in the URL, a reload keeps it
 * filled in.
 */
export function openExample(
  href: string,
  state: unknown,
  scenarioDate: string
): HistoryStep[] {
  return pushOnDate(href, state, scenarioDate, { dialog: "example" })
}

/** Replaces the board's date like any date change, then pushes a dialog on that day as a marked entry. */
function pushOnDate(
  href: string,
  state: unknown,
  date: string,
  dialog: Record<string, string>
): HistoryStep[] {
  const onDate = withParams(href, { date, visit: null, dialog: null })
  return [
    { kind: "replace", url: onDate, state },
    { kind: "push", url: withParams(onDate, dialog), state: DIALOG_ENTRY },
  ]
}

/**
 * Shows the message dialog after a change (decision 11 of milestone 3). These steps run before the board is
 * refetched: the visit dialog closes itself when its visit isn't on the board, and it mustn't do that under the
 * message.
 *
 * - On the board's day (a reassign, a cancel, a move within the day), the message replaces the visit's entry and
 *   keeps its history state, so closing the message works exactly as closing the visit would have.
 * - After a move to another day, the visit's entry becomes the board on the new day, and the message is pushed on
 *   top of it. "Valmis" then shows the visit at its new time, and Back from there returns to the entry under the
 *   visit's, normally the day it was moved from.
 */
export function showMessage(
  href: string,
  state: unknown,
  boardDate: string,
  visitDate: string
): HistoryStep[] {
  if (visitDate === boardDate) {
    return [
      {
        kind: "replace",
        url: withParams(href, { visit: null, dialog: "message" }),
        state,
      },
    ]
  }
  const newDay = withParams(href, {
    date: visitDate,
    visit: null,
    dialog: null,
  })
  return [
    // A board entry, so it loses the dialog mark and keeps any other state.
    {
      kind: "replace",
      url: newDay,
      state: isDialogEntry(state) ? null : state,
    },
    {
      kind: "push",
      url: withParams(newDay, { dialog: "message" }),
      state: DIALOG_ENTRY,
    },
  ]
}

/**
 * Back if the app pushed this entry. A dialog opened straight from a URL (a shared link, a new tab) has no entry of
 * ours under it, and Back would leave the demo, so its parameter is replaced away instead.
 */
export function closeDialog(href: string, state: unknown): HistoryStep {
  return isDialogEntry(state)
    ? { kind: "back" }
    : {
        kind: "replace",
        url: withParams(href, { visit: null, dialog: null }),
        state,
      }
}

/** A `visit` or `dialog` parameter that opens nothing (e.g. `?visit=abc`) is dropped from the URL. */
export function dropInvalidDialog(
  href: string,
  state: unknown
): HistoryStep | null {
  const url = new URL(href)
  const hasParam = DIALOG_PARAMS.some((name) => url.searchParams.has(name))
  return hasParam && dialogFrom(url.searchParams) === null
    ? closeDialog(href, state)
    : null
}

/** The URL with the given parameters set, or removed when null, keeping everything else. */
function withParams(
  href: string,
  changes: Record<string, string | null>
): string {
  const url = new URL(href)
  for (const [name, value] of Object.entries(changes)) {
    if (value === null) {
      url.searchParams.delete(name)
    } else {
      url.searchParams.set(name, value)
    }
  }
  return url.toString()
}
