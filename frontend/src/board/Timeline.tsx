import { cn } from "cn"

import type { DayBoard } from "@/api/schemas"
import { ABSENT_BADGE, visitBadge } from "@/board/badges"
import { HOURS, SLOT_COUNT, timelineColumns } from "@/board/timeline-layout"
import { Badge } from "@/components/ui/badge"
import { formatTime } from "@/lib/dates"

type BoardCleaner = DayBoard["cleaners"][number]
type BoardVisit = BoardCleaner["visits"][number]

/** A thin line at every full hour, behind the visits. */
const HOUR_LINES = `repeating-linear-gradient(to right, var(--color-border) 0 1px, transparent 1px calc(100% / ${HOURS.length}))`

/** The desktop board (768 px and wider): a row per cleaner on a 7:00-18:00 timeline. */
export function Timeline({ board }: { board: DayBoard }) {
  return (
    <div className="hidden overflow-hidden rounded-lg border md:block">
      <div className="grid grid-cols-[8rem_1fr] bg-muted/50 text-xs text-muted-foreground">
        <div />
        <div
          className="grid"
          style={{ gridTemplateColumns: `repeat(${HOURS.length}, 1fr)` }}
        >
          {HOURS.map((hour) => (
            <div key={hour} className="py-1.5 pl-1">
              {hour}
            </div>
          ))}
        </div>
      </div>
      {board.cleaners.map((cleaner) => (
        <TimelineRow key={cleaner.id} cleaner={cleaner} />
      ))}
    </div>
  )
}

function TimelineRow({ cleaner }: { cleaner: BoardCleaner }) {
  return (
    <div className="grid grid-cols-[8rem_1fr] border-t">
      <div className="flex items-center gap-2 px-3 py-2 text-sm font-medium">
        {cleaner.firstName}
        {cleaner.absent && (
          <Badge variant={ABSENT_BADGE.variant}>{ABSENT_BADGE.label}</Badge>
        )}
      </div>
      <div
        className="grid min-h-14 py-1.5"
        style={{
          gridTemplateColumns: `repeat(${SLOT_COUNT}, minmax(0, 1fr))`,
          backgroundImage: HOUR_LINES,
        }}
      >
        {cleaner.visits.map((visit) => (
          <VisitBlock key={visit.id} visit={visit} />
        ))}
      </div>
    </div>
  )
}

function VisitBlock({ visit }: { visit: BoardVisit }) {
  const columns = timelineColumns(visit.startTime, visit.endTime)
  if (!columns) {
    return null
  }
  const badge = visitBadge(visit)
  const time = `${formatTime(visit.startTime)}–${formatTime(visit.endTime)}`
  return (
    <div
      className={cn(
        "row-start-1 mx-px min-w-0 overflow-hidden rounded-md border bg-card px-1.5 py-1 text-xs shadow-xs",
        visit.status === "CANCELLED" && "opacity-50"
      )}
      style={{ gridColumn: `${columns.start} / ${columns.end}` }}
      title={`${time} ${visit.customer.firstName} ${visit.customer.lastName}`}
    >
      <div className="flex items-center gap-1">
        <span className="truncate tabular-nums">{time}</span>
        {badge && (
          <Badge variant={badge.variant} className="h-4 px-1.5 text-[0.65rem]">
            {badge.label}
          </Badge>
        )}
      </div>
      <div className="truncate font-medium">{visit.customer.lastName}</div>
    </div>
  )
}
