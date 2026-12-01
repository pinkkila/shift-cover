import { ApiError } from "@/api/client"
import type { Visit } from "@/api/schemas"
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

/** Decision 3: the dialog closes with a toast. Milestone 3 adds the customer message. */
export function reassignedToast(firstName: string): { title: string } {
  return { title: `${firstName} on nyt tuuraaja.` }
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
