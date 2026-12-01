import { cn } from "cn"

import { useOpenVisits } from "@/api/queries"
import type { Visit } from "@/api/schemas"
import { ErrorBox } from "@/board/BoardStates"
import { buttonVariants } from "@/components/ui/button"
import { Skeleton } from "@/components/ui/skeleton"
import { formatShortDay, formatTime } from "@/lib/dates"
import { petsLabel } from "@/lib/labels"

/**
 * Avoimet käynnit: every open visit from today on, the most urgent first, whatever date the board shows. Next to
 * the timeline on a wide screen, above the board on a phone. A row opens the visit's dialog on the visit's day.
 */
export function OpenVisitsPanel({
  onOpenVisit,
  className,
}: {
  onOpenVisit: (visit: Visit) => void
  className?: string
}) {
  const openVisits = useOpenVisits()
  const count = openVisits.data?.visits.length
  return (
    <section
      aria-labelledby="open-visits-heading"
      className={cn("overflow-hidden rounded-lg border", className)}
    >
      <h2
        id="open-visits-heading"
        className="border-b px-3 py-2 text-sm font-semibold"
      >
        Avoimet käynnit{count !== undefined && ` (${count})`}
      </h2>
      {/* A failed refetch keeps the list it had; the error shows only when there is nothing to show. */}
      {openVisits.data === undefined ? (
        openVisits.isError ? (
          <div className="p-3">
            <ErrorBox
              error={openVisits.error}
              onRetry={() => openVisits.refetch()}
            />
          </div>
        ) : (
          <div className="flex flex-col gap-2 p-3" aria-busy="true">
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-10 w-full" />
          </div>
        )
      ) : openVisits.data.visits.length === 0 ? (
        <p className="px-3 py-2.5 text-sm text-muted-foreground">
          Ei avoimia käyntejä.
        </p>
      ) : (
        // Two columns between 768 and 1023 px, where the panel is above the board and has the whole width. Every
        // row has a bottom border; the list's last pixel is tucked under the panel's own border (-mb-px with the
        // panel's overflow-hidden), so the last row doesn't draw a second line.
        <ul className="-mb-px grid md:grid-cols-2 lg:grid-cols-1">
          {openVisits.data.visits.map((visit) => (
            <OpenVisitRow key={visit.id} visit={visit} onOpen={onOpenVisit} />
          ))}
        </ul>
      )}
    </section>
  )
}

/**
 * The whole row is one button. "Etsi tuuraaja" only looks like a button of its own: a button can't hold another,
 * and the row and the label do the same thing. The row has the open visits' light red, as on the board, and the label
 * is a primary button: red says the state, petrol the action (decision 10 of milestone 4b).
 */
function OpenVisitRow({
  visit,
  onOpen,
}: {
  visit: Visit
  onOpen: (visit: Visit) => void
}) {
  const pets = petsLabel(visit.customer.pets)
  const when = `${formatShortDay(visit.date)} ${formatTime(visit.startTime)}–${formatTime(visit.endTime)}`
  return (
    <li className="border-b md:odd:border-r lg:odd:border-r-0">
      <button
        type="button"
        onClick={() => onOpen(visit)}
        className="flex w-full cursor-pointer items-center gap-3 bg-destructive/5 px-3 py-2.5 text-left text-sm outline-none hover:bg-destructive/10 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:ring-inset"
      >
        <span className="min-w-0 flex-1">
          <span className="block font-medium tabular-nums">{when}</span>
          <span className="block truncate text-muted-foreground">
            {visit.customer.firstName} {visit.customer.lastName}
            {pets && ` · ${pets}`}
          </span>
        </span>
        <span className={cn(buttonVariants({ size: "sm" }))}>
          Etsi tuuraaja
        </span>
      </button>
    </li>
  )
}
