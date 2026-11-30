import { useState } from "react"

import { useDayBoard, useScenario } from "@/api/queries"
import { BoardSkeleton, ErrorBox, Notice } from "@/board/BoardStates"
import { CleanerList } from "@/board/CleanerList"
import { DateNav } from "@/board/DateNav"
import { Timeline } from "@/board/Timeline"
import { isWeekend } from "@/lib/dates"
import { boardDate, replaceDateInUrl } from "@/lib/url-state"

/**
 * The day board. It opens on `?date=` or, without one, on the scenario date from the server, so "today" never
 * comes from the device clock. A changed date goes into the URL, so a reload keeps the day.
 */
export function DayBoardPage() {
  const scenario = useScenario()
  const [selectedDate, setSelectedDate] = useState<string | null>(null)
  const date =
    selectedDate ??
    (scenario.data && boardDate(window.location.search, scenario.data.date))

  if (!date) {
    return scenario.isError ? (
      <ErrorBox error={scenario.error} onRetry={() => scenario.refetch()} />
    ) : (
      <BoardSkeleton />
    )
  }

  function changeDate(next: string) {
    setSelectedDate(next)
    replaceDateInUrl(next)
  }

  return (
    <div className="space-y-4">
      <DateNav date={date} onChange={changeDate} />
      <BoardForDate date={date} />
    </div>
  )
}

function BoardForDate({ date }: { date: string }) {
  const weekend = isWeekend(date)
  // Nothing to fetch on a weekend: there are never visits.
  const board = useDayBoard(weekend ? undefined : date)

  if (weekend) {
    return <Notice>Viikonloppuna ei ole käyntejä.</Notice>
  }
  if (board.isPending) {
    return <BoardSkeleton />
  }
  if (board.isError) {
    return <ErrorBox error={board.error} onRetry={() => board.refetch()} />
  }
  if (board.data.cleaners.every((cleaner) => cleaner.visits.length === 0)) {
    return <Notice>Ei käyntejä tälle päivälle.</Notice>
  }
  return (
    <>
      <Timeline board={board.data} />
      <CleanerList board={board.data} />
    </>
  )
}
