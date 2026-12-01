import { toast } from "@/components/ui/toast"
import { serverErrorToast } from "@/lib/errors"

/** Long enough to read the error ID out. */
const SERVER_ERROR_TIMEOUT_MS = 10_000

/** For every action (TanStack mutation): a server error gets a toast with its error ID. */
export function showServerErrorToast(error: Error): void {
  const content = serverErrorToast(error)
  if (content) {
    toast.add({
      ...content,
      type: "error",
      priority: "high",
      timeout: SERVER_ERROR_TIMEOUT_MS,
    })
  }
}
