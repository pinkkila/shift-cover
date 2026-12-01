import { ApiError } from "@/api/client"
import { errorMessage } from "@/lib/errors"

/**
 * What the confirmation says when the reset fails, e.g. with no connection, so the message is next to the button that
 * was pressed. A server error (5xx) already has its toast with the error ID, so the dialog adds nothing.
 */
export function resetErrorMessage(error: unknown): string | null {
  if (!(error instanceof ApiError)) {
    return errorMessage("INTERNAL_ERROR")
  }
  if (error.status !== null && error.status >= 500) {
    return null
  }
  return errorMessage(error.code)
}
