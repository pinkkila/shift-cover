import { ApiError } from "@/api/client"

/** The backend's `ProblemType` codes. A test checks this list against the backend's enum. */
export const BACKEND_ERROR_CODES = [
  "VALIDATION_FAILED",
  "MALFORMED_REQUEST",
  "NOT_FOUND",
  "METHOD_NOT_ALLOWED",
  "UNSUPPORTED_MEDIA_TYPE",
  "VERSION_CONFLICT",
  "ABSENCE_EXISTS",
  "SCHEDULE_CONFLICT",
  "DATA_CONFLICT",
  "RULE_VIOLATION",
  "INTERNAL_ERROR",
] as const

/** Errors the frontend detects itself: no answer at all, or an answer it can't read. */
export const FRONTEND_ERROR_CODES = [
  "NETWORK_ERROR",
  "INVALID_RESPONSE",
] as const

export type ErrorCode =
  (typeof BACKEND_ERROR_CODES)[number] | (typeof FRONTEND_ERROR_CODES)[number]

const MESSAGES: Record<ErrorCode, string> = {
  VALIDATION_FAILED: "Tarkista lomakkeen tiedot.",
  MALFORMED_REQUEST:
    "Pyyntö oli virheellinen. Päivitä sivu ja yritä uudelleen.",
  NOT_FOUND: "Tietoa ei löytynyt. Demo on ehkä nollattu, joten päivitä sivu.",
  METHOD_NOT_ALLOWED:
    "Toimintoa ei voitu tehdä. Päivitä sivu ja yritä uudelleen.",
  UNSUPPORTED_MEDIA_TYPE:
    "Toimintoa ei voitu tehdä. Päivitä sivu ja yritä uudelleen.",
  // Shown in the visit dialog, which has already refetched the board and the suggestions.
  VERSION_CONFLICT: "Tilanne muuttui, ehdotukset päivitettiin.",
  ABSENCE_EXISTS: "Siivoojalle on jo ilmoitettu poissaolo näille päiville.",
  SCHEDULE_CONFLICT:
    "Siivoojalle ehdittiin juuri varata toinen käynti samaan aikaan. Ehdotukset päivitettiin.",
  DATA_CONFLICT:
    "Tiedot muuttuivat samaan aikaan. Päivitä sivu ja yritä uudelleen.",
  RULE_VIOLATION: "Muutos ei ole mahdollinen.",
  INTERNAL_ERROR: "Odottamaton virhe. Yritä hetken kuluttua uudelleen.",
  NETWORK_ERROR:
    "Palvelimeen ei saatu yhteyttä. Tarkista verkkoyhteys ja yritä uudelleen.",
  INVALID_RESPONSE:
    "Palvelimen vastausta ei voitu lukea. Päivitä sivu ja yritä uudelleen.",
}

/** The Finnish message for a code. A code this version doesn't know gets the generic one. */
export function errorMessage(code: string): string {
  return Object.hasOwn(MESSAGES, code)
    ? MESSAGES[code as ErrorCode]
    : MESSAGES.INTERNAL_ERROR
}

/**
 * The toast for an action that failed on the server, with the request ID, so a reported error can be found in the
 * logs. Null for every other error: the dialog that took the action shows those itself.
 */
export function serverErrorToast(
  error: unknown
): { title: string; description: string | undefined } | null {
  if (
    !(error instanceof ApiError) ||
    error.status === null ||
    error.status < 500
  ) {
    return null
  }
  return {
    title: errorMessage(error.code),
    description: error.errorId ? `Virhetunnus: ${error.errorId}` : undefined,
  }
}
