import { AbsenceDialog } from "@/absence/AbsenceDialog"
import { useDayBoard, useScenario } from "@/api/queries"
import type { Visit } from "@/api/schemas"
import { BoardSkeleton, ErrorBox, Notice } from "@/board/BoardStates"
import { PAST_DAY } from "@/board/badges"
import { CleanerList } from "@/board/CleanerList"
import { DateNav } from "@/board/DateNav"
import { OpenVisitsPanel } from "@/board/OpenVisitsPanel"
import { ScenarioHint } from "@/board/ScenarioHint"
import { Timeline } from "@/board/Timeline"
import { Button } from "@/components/ui/button"
import { isWeekend } from "@/lib/dates"
import { useUrlState } from "@/lib/use-url-state"
import { MessageDialog } from "@/visit/MessageDialog"
import { VisitDialog } from "@/visit/VisitDialog"

/**
 * The "Kokeile näin" hint, the day board and the Avoimet käynnit panel. The board opens on `?date=` or, without one, on the scenario date
 * from the server, so "today" never comes from the device clock. The date lives in the URL, so a reload keeps it.
 * A visit on the board or in the panel opens the visit dialog on the visit's day (decision 12).
 */
export function DayBoardPage() {
  const scenario = useScenario()
  const url = useUrlState()
  const date = url.date ?? scenario.data?.date

  if (!date) {
    return scenario.isError ? (
      <ErrorBox error={scenario.error} onRetry={() => scenario.refetch()} />
    ) : (
      <BoardSkeleton />
    )
  }

  const openVisit = (visit: Visit) => url.openVisit(visit.id, visit.date)

  // The panel comes first in the page, so on a phone the most urgent work is at the top. From 1024 px it moves to
  // a column of its own; narrower, the timeline needs the whole width.
  return (
    <div className="flex flex-col gap-4">
      <ScenarioHint />
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
          <DateNav date={date} onChange={url.setDate} />
          <PastDayNote date={date} />
        </div>
        {/* The app's main action. Until the example starts, the hint's "Aloita esimerkki" is primary too; both open
            the same dialog (decision 10 of milestone 4b). */}
        <Button onClick={url.openAbsenceDialog}>Ilmoita poissaolo</Button>
      </div>
      <AbsenceDialog boardDate={date} />
      <VisitDialog date={date} />
      <MessageDialog />
      <div className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_18rem] lg:items-start">
        <OpenVisitsPanel
          onOpenVisit={openVisit}
          className="lg:col-start-2 lg:row-start-1"
        />
        <div className="min-w-0 lg:col-start-1 lg:row-start-1">
          <BoardForDate date={date} onOpenVisit={openVisit} />
        </div>
      </div>
    </div>
  )
}

/**
 * "Mennyttä päivää ei voi muuttaa." next to the date on a past day, so the board doesn't look editable. The board's
 * `past` comes from the server's clock, never the device's. On a phone it wraps under the date.
 */
function PastDayNote({ date }: { date: string }) {
  const board = useDayBoard(isWeekend(date) ? undefined : date)
  return board.data?.past ? (
    <p className="text-sm text-muted-foreground">{PAST_DAY}</p>
  ) : null
}

function BoardForDate({
  date,
  onOpenVisit,
}: {
  date: string
  onOpenVisit: (visit: Visit) => void
}) {
  const weekend = isWeekend(date)
  // Nothing to fetch on a weekend: there are never visits.
  const board = useDayBoard(weekend ? undefined : date)

  if (weekend) {
    return <Notice>Viikonloppuna ei ole käyntejä.</Notice>
  }
  // A failed refetch (e.g. on focus while the server restarts) keeps the board it had; the error shows only when
  // there is nothing to show. Any action on it gets its own answer.
  if (board.data === undefined) {
    return board.isError ? (
      <ErrorBox error={board.error} onRetry={() => board.refetch()} />
    ) : (
      <BoardSkeleton />
    )
  }
  if (board.data.cleaners.every((cleaner) => cleaner.visits.length === 0)) {
    return <Notice>Ei käyntejä tälle päivälle.</Notice>
  }
  return (
    <>
      <Timeline board={board.data} onOpenVisit={onOpenVisit} />
      <CleanerList board={board.data} onOpenVisit={onOpenVisit} />
    </>
  )
}
