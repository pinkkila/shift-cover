import {
  type QueryClient,
  skipToken,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query"

import { apiFetch } from "@/api/client"
import {
  DayBoardSchema,
  OpenVisitsSchema,
  ReassignResponseSchema,
  ReportAbsenceResponseSchema,
  ScenarioSchema,
  SubstitutesSchema,
} from "@/api/schemas"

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

export type ReportAbsenceRequest = {
  cleanerId: number
  startDate: string
  endDate: string
  type: "SICK_LEAVE" | "CHILD_CARE_LEAVE" | "VACATION" | "OTHER"
}

/**
 * Reports an absence. The board and the panel are refetched before the mutation resolves, so the visits already
 * show "Avoin" when the dialog closes.
 */
export function useReportAbsence() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (request: ReportAbsenceRequest) =>
      apiFetch("/api/absences", ReportAbsenceResponseSchema, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(request),
      }),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ["day"] }),
        queryClient.invalidateQueries({ queryKey: ["open-visits"] }),
      ]),
  })
}

/**
 * The ranked suggestions for a visit; asked only for a visit that can be reassigned (`canReassign`). Never kept
 * after the dialog closes (`gcTime: 0`): any change elsewhere can make them stale, so each opening fetches them.
 */
export function useSubstitutes(visitId: number) {
  return useQuery({
    queryKey: ["substitutes", visitId],
    queryFn: ({ signal }) =>
      apiFetch(`/api/visits/${visitId}/substitutes`, SubstitutesSchema, {
        signal,
      }),
    gcTime: 0,
  })
}

export type ReassignRequest = {
  visitId: number
  cleanerId: number
  /** The version the supervisor saw, so a change made in between gives a 409. */
  version: number
}

/**
 * Makes the cleaner the visit's tuuraaja. The board and the panel are refetched before the mutation resolves, so
 * the visit is already on the tuuraaja's row when the dialog closes.
 */
export function useReassign() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ visitId, cleanerId, version }: ReassignRequest) =>
      apiFetch(`/api/visits/${visitId}/reassign`, ReassignResponseSchema, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ cleanerId, version }),
      }),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ["day"] }),
        queryClient.invalidateQueries({ queryKey: ["open-visits"] }),
      ]),
  })
}

/** When an action showed that the screen was out of date: the board, the panel and the suggestions. */
export function refreshVisits(queryClient: QueryClient) {
  return Promise.all([
    queryClient.invalidateQueries({ queryKey: ["day"] }),
    queryClient.invalidateQueries({ queryKey: ["open-visits"] }),
    queryClient.invalidateQueries({ queryKey: ["substitutes"] }),
  ])
}
