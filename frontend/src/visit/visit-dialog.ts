import { ApiError } from "@/api/client"
import type { Slot, Visit } from "@/api/schemas"
import { formatShortDay, formatTime } from "@/lib/dates"
import { errorMessage } from "@/lib/errors"

// The visit dialog's rules, as plain functions so they are tested without a browser.

/**
 * A tuuraaja can be chosen for an open visit, or changed on a visit that has one, on a day that isn't past
 * (decision 8). Only then does the dialog ask for suggestions, so a click on any other visit never gets a 422.
 */
export function canReassign(
  visit: Pick<Visit, "status" | "substitute">,
  past: boolean
): boolean {
  if (past) {
    return false
  }
  return (
    visit.status === "NEEDS_REASSIGNMENT" ||
    (visit.status === "SCHEDULED" && visit.substitute)
  )
}

/**
 * Any visit that isn't cancelled can be moved, on a day that isn't past: open, with a tuuraaja or with its
 * vakiosiivooja. Only then does the dialog ask for free times.
 */
export function canMove(visit: Pick<Visit, "status">, past: boolean): boolean {
  return !past && visit.status !== "CANCELLED"
}

/**
 * Only an open visit can be cancelled, on a day that isn't past: it is the last resort when nobody can take the
 * visit, and its message ("valitettavasti peruttu") fits only a cancellation by the company.
 */
export function canCancel(
  visit: Pick<Visit, "status">,
  past: boolean
): boolean {
  return !past && visit.status === "NEEDS_REASSIGNMENT"
}

/**
 * A move always puts the visit back on its vakiosiivooja. The dialog says so when the visit is open or has a
 * tuuraaja, because then the move also changes who comes.
 */
export function movesBackToVakiosiivooja(
  visit: Pick<Visit, "status" | "substitute">
): boolean {
  return visit.status === "NEEDS_REASSIGNMENT" || visit.substitute
}

/** A suggested time's button: "ti 1.12. 8.00". */
export function slotLabel(slot: Slot): string {
  return `${formatShortDay(slot.date)} ${formatTime(slot.startTime)}`
}

/** What the dialog does when an action on the visit fails. */
export type VisitErrorAction =
  /** A server error: its toast with the error ID (the query client's `MutationCache`) already tells. */
  | { kind: "none" }
  /** The visit or the cleaner is gone, e.g. after a demo reset: close the dialog, refetch and say why. */
  | { kind: "close"; toast: { title: string; description: string } }
  /**
   * A message in the dialog. `refetch` when the answer shows that the screen was out of date: the board, the panel
   * and the suggestions are fetched again, so the dialog shows the current state and version.
   */
  | { kind: "show"; refetch: boolean; message: string; details: string[] }

export function visitErrorAction(error: unknown): VisitErrorAction {
  if (!(error instanceof ApiError)) {
    return show(false, "INTERNAL_ERROR")
  }
  if (error.status === null) {
    // No answer at all: fetching again wouldn't get one either.
    return show(false, error.code)
  }
  if (error.status >= 500) {
    return { kind: "none" }
  }
  switch (error.status) {
    case 404:
      return {
        kind: "close",
        toast: {
          title: "Käyntiä ei löytynyt.",
          description: "Demo on ehkä nollattu, joten näkymä päivitettiin.",
        },
      }
    case 409:
      // A stale version, or the cleaner was booked in between: "Tilanne muuttui, ehdotukset päivitettiin."
      return show(true, error.code)
    case 422:
      // The suggestions come from the same rules, so a broken rule means they were out of date too.
      return show(
        true,
        error.code,
        error.violations.map((violation) => violation.message)
      )
    default:
      return show(false, error.code)
  }
}

function show(
  refetch: boolean,
  code: string,
  details: string[] = []
): VisitErrorAction {
  return { kind: "show", refetch, message: errorMessage(code), details }
}
