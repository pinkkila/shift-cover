import { skipToken, useQuery } from "@tanstack/react-query"

import { apiFetch } from "@/api/client"
import { DayBoardSchema, OpenVisitsSchema, ScenarioSchema } from "@/api/schemas"

/** The scenario cleaner and date. The board opens on this date, so "today" always comes from the server. */
export function useScenario() {
  return useQuery({
    queryKey: ["scenario"],
    queryFn: ({ signal }) =>
      apiFetch("/api/demo/scenario", ScenarioSchema, { signal }),
  })
}

/** The day board for a date; waits while the date isn't known yet. */
export function useDayBoard(date: string | undefined) {
  return useQuery({
    queryKey: ["day", date],
    queryFn:
      date === undefined
        ? skipToken
        : ({ signal }) =>
            apiFetch(
              `/api/day?date=${encodeURIComponent(date)}`,
              DayBoardSchema,
              { signal }
            ),
  })
}

/** The Avoimet käynnit panel: every open visit from today on, whatever date the board shows. */
export function useOpenVisits() {
  return useQuery({
    queryKey: ["open-visits"],
    queryFn: ({ signal }) =>
      apiFetch("/api/open-visits", OpenVisitsSchema, { signal }),
  })
}
