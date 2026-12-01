import { cn } from "cn"

import { useOpenVisits } from "@/api/queries"
import type { Visit } from "@/api/schemas"
import { ErrorBox } from "@/board/BoardStates"
import { Skeleton } from "@/components/ui/skeleton"
import { formatShortDay, formatTime } from "@/lib/dates"
import { petsLabel } from "@/lib/labels"

/**
 * Avoimet käynnit: every open visit from today on, the most urgent first, whatever date the board shows. Next to
 * the timeline on a wide screen, above the board on a phone. The visit dialog that its rows open comes in step 10.
 */
export function OpenVisitsPanel({ className }: { className?: string }) {
  const openVisits = useOpenVisits()
  const count = openVisits.data?.visits.length
  return (
    <section
      aria-labelledby="open-visits-heading"
      className={cn("rounded-lg border", className)}
    >
      <h2
        id="open-visits-heading"
        className="border-b px-3 py-2 text-sm font-semibold"
      >
        Avoimet käynnit{count !== undefined && ` (${count})`}
      </h2>
      {openVisits.isPending ? (
        <div className="flex flex-col gap-2 p-3" aria-busy="true">
          <Skeleton className="h-10 w-full" />
          <Skeleton className="h-10 w-full" />
        </div>
      ) : openVisits.isError ? (
        <div className="p-3">
          <ErrorBox
            error={openVisits.error}
            onRetry={() => openVisits.refetch()}
          />
        </div>
      ) : openVisits.data.visits.length === 0 ? (
        <p className="px-3 py-2.5 text-sm text-muted-foreground">
          Ei avoimia käyntejä.
        </p>
      ) : (
        <ul className="divide-y">
          {openVisits.data.visits.map((visit) => (
            <OpenVisitRow key={visit.id} visit={visit} />
          ))}
        </ul>
      )}
    </section>
  )
}

function OpenVisitRow({ visit }: { visit: Visit }) {
  const pets = petsLabel(visit.customer.pets)
  const when = `${formatShortDay(visit.date)} ${formatTime(visit.startTime)}–${formatTime(visit.endTime)}`
  return (
    <li className="px-3 py-2.5 text-sm">
      <div className="font-medium tabular-nums">{when}</div>
      <div className="truncate text-muted-foreground">
        {visit.customer.firstName} {visit.customer.lastName}
        {pets && ` · ${pets}`}
      </div>
    </li>
  )
}
