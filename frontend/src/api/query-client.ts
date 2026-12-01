import { MutationCache, QueryClient } from "@tanstack/react-query"

import { ApiError } from "@/api/client"
import { showServerErrorToast } from "@/lib/toasts"

/**
 * A 4xx, or an answer that didn't match its schema, would only come back the same, so it isn't retried. A network
 * failure or a 5xx (e.g. the app restarting behind Caddy) gets one retry.
 */
export function shouldRetry(failureCount: number, error: Error): boolean {
  if (
    error instanceof ApiError &&
    error.status !== null &&
    error.status < 500
  ) {
    return false
  }
  return failureCount < 1
}

export const queryClient = new QueryClient({
  defaultOptions: { queries: { retry: shouldRetry } },
  // A failed query shows its error where its data would be; a failed action can't, so a server error gets a toast.
  mutationCache: new MutationCache({ onError: showServerErrorToast }),
})
