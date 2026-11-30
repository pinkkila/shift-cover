import type { ReactNode } from "react"

import { ApiError } from "@/api/client"
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert"
import { Button } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import { errorMessage } from "@/lib/errors"

/** While the board loads: one bar per cleaner row. */
export function BoardSkeleton() {
  return (
    <div className="space-y-2" aria-busy="true" aria-label="Ladataan">
      {Array.from({ length: 7 }, (_, index) => (
        <Skeleton key={index} className="h-14 w-full" />
      ))}
    </div>
  )
}

/** A short message instead of the board, e.g. for a weekend. */
export function Notice({ children }: { children: ReactNode }) {
  return (
    <p className="rounded-lg border px-4 py-6 text-center text-sm text-muted-foreground">
      {children}
    </p>
  )
}

/**
 * The message for the error's code, a retry button, and for a server error its ID, so a reported error can be
 * found in the logs.
 */
export function ErrorBox({
  error,
  onRetry,
}: {
  error: Error
  onRetry: () => void
}) {
  const apiError = error instanceof ApiError ? error : null
  const errorId =
    apiError && apiError.status !== null && apiError.status >= 500
      ? apiError.errorId
      : null
  return (
    <Alert variant="destructive">
      <AlertTitle>
        {errorMessage(apiError?.code ?? "INTERNAL_ERROR")}
      </AlertTitle>
      {errorId && <AlertDescription>Virhetunnus: {errorId}</AlertDescription>}
      <div className="mt-2">
        <Button variant="outline" className="h-11 md:h-8" onClick={onRetry}>
          Yritä uudelleen
        </Button>
      </div>
    </Alert>
  )
}
