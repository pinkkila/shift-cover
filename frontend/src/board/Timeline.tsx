import { cn } from "cn"

import type { DayBoard, Visit } from "@/api/schemas"
import { ABSENT_BADGE, NO_VISITS, visitBadge } from "@/board/badges"
import { HOURS, SLOT_COUNT, timelineColumns } from "@/board/timeline-layout"
import { Badge } from "@/components/ui/badge"
import { formatTime } from "@/lib/dates"

type BoardCleaner = DayBoard["cleaners"][number]
type OpenVisit = (visit: Visit) => void

/** A thin line at every full hour, behind the visits. */
const HOUR_LINES = `repeating-linear-gradient(to right, var(--color-border) 0 1px, transparent 1px calc(100% / ${HOURS.length}))`

/** The desktop board (768 px and wider): a row per cleaner on an 8:00-17:00 timeline. A visit opens its dialog. */
export function Timeline({
  board,
  onOpenVisit,
}: {
  board: DayBoard
  onOpenVisit: OpenVisit
}) {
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
        <TimelineRow
          key={cleaner.id}
          cleaner={cleaner}
          onOpenVisit={onOpenVisit}
        />
      ))}
    </div>
  )
}

function TimelineRow({
  cleaner,
  onOpenVisit,
}: {
  cleaner: BoardCleaner
  onOpenVisit: OpenVisit
}) {
  // A group named after the cleaner, so a screen reader says whose visits they are.
  return (
    <div
      role="group"
      aria-label={cleaner.firstName}
      className="grid grid-cols-[8rem_1fr] border-t"
    >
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
        {cleaner.visits.length === 0 ? (
          // Centred, on the page's background so the hour lines don't run through it: the row's empty state.
          <span className="col-span-full self-center justify-self-center rounded-md bg-background px-2 text-sm text-muted-foreground">
            {NO_VISITS}
          </span>
        ) : (
          cleaner.visits.map((visit) => (
            <VisitBlock key={visit.id} visit={visit} onOpen={onOpenVisit} />
          ))
        )}
      </div>
    </div>
  )
}

function VisitBlock({ visit, onOpen }: { visit: Visit; onOpen: OpenVisit }) {
  const columns = timelineColumns(visit.startTime, visit.endTime)
  if (!columns) {
    return null
  }
  const badge = visitBadge(visit)
  const time = `${formatTime(visit.startTime)}–${formatTime(visit.endTime)}`
  // A button holds only phrasing content, so the lines are spans. The badge has a line of its own, so it never cuts
  // the time; a row with a badge grows a little. An open visit is tinted red, which repeats its "Avoin".
  return (
    <button
      type="button"
      onClick={() => onOpen(visit)}
      className={cn(
        "row-start-1 mx-px min-w-0 cursor-pointer overflow-hidden rounded-md border bg-card px-1.5 py-1 text-left text-xs shadow-xs outline-none hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50",
        visit.status === "NEEDS_REASSIGNMENT" &&
          "border-destructive/40 bg-destructive/5 hover:bg-destructive/10",
        visit.status === "CANCELLED" && "opacity-50"
      )}
      style={{ gridColumn: `${columns.start} / ${columns.end}` }}
      title={`${time} ${visit.customer.firstName} ${visit.customer.lastName}`}
    >
      <span className="block truncate tabular-nums">{time}</span>
      <span className="block truncate font-medium">
        {visit.customer.lastName}
      </span>
      {badge && (
        <Badge
          variant={badge.variant}
          className="mt-0.5 h-4 px-1.5 text-[0.65rem]"
        >
          {badge.label}
        </Badge>
      )}
    </button>
  )
}
