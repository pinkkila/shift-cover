import type { CustomerMessage } from "@/api/schemas"
import type { Dialog } from "@/lib/url-state"

// The message dialog's rule, as a plain function so it is tested without a browser.

/**
 * Whether the message dialog shows. Its URL parameter without a message in memory means that the page was reloaded:
 * the message is gone, because it is never stored (decision 10 of milestone 3), so the parameter is dropped.
 */
export function messageDialogState(
  dialog: Dialog | null,
  message: CustomerMessage | null
): "open" | "closed" | "drop" {
  if (dialog?.kind !== "message") {
    return "closed"
  }
  return message === null ? "drop" : "open"
}
