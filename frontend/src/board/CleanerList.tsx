import { cn } from "cn"

import type { DayBoard, Visit } from "@/api/schemas"
import { ABSENT_BADGE, NO_VISITS, visitBadge } from "@/board/badges"
import { Badge } from "@/components/ui/badge"
import { formatTime } from "@/lib/dates"

/**
 * The phone board (narrower than 768 px): one compact list per cleaner, under a shaded bar with the cleaner's name.
 * A visit opens its dialog; an open one is tinted red, which repeats its "Avoin".
 */
export function CleanerList({
  board,
  onOpenVisit,
}: {
  board: DayBoard
  onOpenVisit: (visit: Visit) => void
}) {
  return (
    <ul className="divide-y overflow-hidden rounded-lg border md:hidden">
      {board.cleaners.map((cleaner) => (
        <li key={cleaner.id}>
          {/* A group named after the cleaner, as on the timeline. Inside the item, so the list stays a list. */}
          <div role="group" aria-label={cleaner.firstName}>
            <div className="flex items-center gap-2 bg-muted/50 px-3 py-2 text-sm font-medium">
              {cleaner.firstName}
              {cleaner.absent && (
                <Badge variant={ABSENT_BADGE.variant}>
                  {ABSENT_BADGE.label}
                </Badge>
              )}
            </div>
            {cleaner.visits.length === 0 ? (
              <p className="px-3 py-2.5 text-sm text-muted-foreground">
                {NO_VISITS}
              </p>
            ) : (
              // Half the padding here and half on the rows: a row's colour reaches past its text, which stays in line
              // with the name.
              <ul className="flex flex-col gap-0.5 px-1.5 py-1">
                {cleaner.visits.map((visit) => {
                  const badge = visitBadge(visit)
                  return (
                    <li key={visit.id}>
                      <button
                        type="button"
                        onClick={() => onOpenVisit(visit)}
                        className={cn(
                          "flex min-h-11 w-full cursor-pointer items-center gap-3 rounded-md px-1.5 text-left text-sm outline-none hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50",
                          visit.status === "NEEDS_REASSIGNMENT" &&
                            "bg-destructive/5 hover:bg-destructive/10",
                          visit.status === "CANCELLED" && "opacity-50"
                        )}
                      >
                        <span className="w-24 shrink-0 tabular-nums">
                          {formatTime(visit.startTime)}–
                          {formatTime(visit.endTime)}
                        </span>
                        <span className="truncate">
                          {visit.customer.lastName}
                        </span>
                        {badge && (
                          <Badge variant={badge.variant} className="ml-auto">
                            {badge.label}
                          </Badge>
                        )}
                      </button>
                    </li>
                  )
                })}
              </ul>
            )}
          </div>
        </li>
      ))}
    </ul>
  )
}
