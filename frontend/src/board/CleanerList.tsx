import { cn } from "cn"

import type { DayBoard } from "@/api/schemas"
import { ABSENT_BADGE, visitBadge } from "@/board/badges"
import { Badge } from "@/components/ui/badge"
import { formatTime } from "@/lib/dates"

/** The phone board (narrower than 768 px): one compact list per cleaner. */
export function CleanerList({ board }: { board: DayBoard }) {
  return (
    <ul className="divide-y rounded-lg border md:hidden">
      {board.cleaners.map((cleaner) => (
        <li key={cleaner.id} className="px-3 py-2.5">
          <div className="flex items-center gap-2 text-sm font-medium">
            {cleaner.firstName}
            {cleaner.absent && (
              <Badge variant={ABSENT_BADGE.variant}>{ABSENT_BADGE.label}</Badge>
            )}
          </div>
          {cleaner.visits.length === 0 ? (
            <p className="mt-1 text-sm text-muted-foreground">Ei käyntejä.</p>
          ) : (
            <ul className="mt-1 space-y-1">
              {cleaner.visits.map((visit) => {
                const badge = visitBadge(visit)
                return (
                  <li
                    key={visit.id}
                    className={cn(
                      "flex items-center gap-3 text-sm",
                      visit.status === "CANCELLED" && "opacity-50"
                    )}
                  >
                    <span className="w-24 shrink-0 tabular-nums">
                      {formatTime(visit.startTime)}–{formatTime(visit.endTime)}
                    </span>
                    <span className="truncate">{visit.customer.lastName}</span>
                    {badge && (
                      <Badge variant={badge.variant} className="ml-auto">
                        {badge.label}
                      </Badge>
                    )}
                  </li>
                )
              })}
            </ul>
          )}
        </li>
      ))}
    </ul>
  )
}
