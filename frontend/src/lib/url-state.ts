import { parseIsoDate } from "@/lib/dates"

// The board's state lives in the URL, so a reload keeps the day and an open dialog, and the phone's Back button
// closes a dialog instead of leaving the demo. These functions are pure: they read a URL and `history.state` and
// return the history steps to take. `use-url-state.ts` applies them. `view=log` comes with Muutosloki.

/** An open dialog: `?visit=41`, `?dialog=absence`, or `?dialog=message` after a change. */
export type Dialog =
  { kind: "visit"; visitId: number } | { kind: "absence" } | { kind: "message" }

export type UrlState = {
  /** `?date=` if it is a real ISO date, otherwise null (the board then opens on the scenario date). */
  date: string | null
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
    dialog: dialogFrom(params),
  }
}

function dialogFrom(params: URLSearchParams): Dialog | null {
  const visit = params.get("visit")
  if (visit !== null && VISIT_ID.test(visit)) {
    return { kind: "visit", visitId: Number(visit) }
  }
  switch (params.get("dialog")) {
    case "absence":
      return { kind: "absence" }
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
  const onDate = withParams(href, { date, visit: null, dialog: null })
  return [
    { kind: "replace", url: onDate, state },
    {
      kind: "push",
      url: withParams(onDate, { visit: String(visitId) }),
      state: DIALOG_ENTRY,
    },
  ]
}

export function openAbsenceDialog(href: string): HistoryStep {
  return {
    kind: "push",
    url: withParams(href, { dialog: "absence", visit: null }),
    state: DIALOG_ENTRY,
  }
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
