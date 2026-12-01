import {
  type QueryClient,
  skipToken,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query"

import { apiFetch } from "@/api/client"
import {
  ChangeLogSchema,
  DayBoardSchema,
  NoContentSchema,
  OpenVisitsSchema,
  RescheduleOptionsSchema,
  ReportAbsenceResponseSchema,
  ScenarioSchema,
  SubstitutesSchema,
  VisitChangeSchema,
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
 * Reports an absence. The board, the panel, the change log and the scenario (for the hint) are refetched before the
 * mutation resolves, so the visits already show "Avoin" when the dialog closes.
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
        queryClient.invalidateQueries({ queryKey: ["events"] }),
        queryClient.invalidateQueries({ queryKey: ["scenario"] }),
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
 * Makes the cleaner the visit's tuuraaja, and resolves with the visit and the customer's message. It doesn't refetch
 * anything itself: the caller shows the message first and then calls `refreshVisits` (decision 11 of milestone 3),
 * because the refetched board may no longer have the visit, and the visit dialog would close itself under the
 * message.
 */
export function useReassign() {
  return useMutation({
    mutationFn: ({ visitId, cleanerId, version }: ReassignRequest) =>
      apiFetch(`/api/visits/${visitId}/reassign`, VisitChangeSchema, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ cleanerId, version }),
      }),
  })
}

/**
 * Free times to move a visit to, for its vakiosiivooja; asked only for a visit that can be moved (`canMove`). Never
 * kept after the dialog closes (`gcTime: 0`), like the suggestions.
 */
export function useRescheduleOptions(visitId: number) {
  return useQuery({
    queryKey: ["reschedule-options", visitId],
    queryFn: ({ signal }) =>
      apiFetch(
        `/api/visits/${visitId}/reschedule-options`,
        RescheduleOptionsSchema,
        { signal }
      ),
    gcTime: 0,
  })
}

export type RescheduleRequest = {
  visitId: number
  date: string
  startTime: string
  /** The version the supervisor saw, so a change made in between gives a 409. */
  version: number
}

/**
 * Moves the visit to a new time, back on its vakiosiivooja, and resolves with the visit and the customer's message.
 * Like `useReassign`, it refetches nothing itself: the caller shows the message first (decision 11 of milestone 3).
 */
export function useReschedule() {
  return useMutation({
    mutationFn: ({ visitId, date, startTime, version }: RescheduleRequest) =>
      apiFetch(`/api/visits/${visitId}/reschedule`, VisitChangeSchema, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ date, startTime, version }),
      }),
  })
}

export type CancelVisitRequest = {
  visitId: number
  /** The version the supervisor saw, so a change made in between gives a 409. */
  version: number
}

/**
 * Cancels an open visit, the last resort, and resolves with the visit and the customer's message. Like the other
 * changes, it refetches nothing itself: the caller shows the message first (decision 11 of milestone 3).
 */
export function useCancelVisit() {
  return useMutation({
    mutationFn: ({ visitId, version }: CancelVisitRequest) =>
      apiFetch(`/api/visits/${visitId}/cancel`, VisitChangeSchema, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ version }),
      }),
  })
}

/**
 * Muutosloki, the newest changes first. The demo is shared, so it is fetched again whenever the view opens: other
 * reviewers may have changed something meanwhile.
 */
export function useChangeLog() {
  return useQuery({
    queryKey: ["events"],
    queryFn: ({ signal }) =>
      apiFetch("/api/events", ChangeLogSchema, { signal }),
  })
}

/**
 * "Nollaa demo": the demo is generated again for everyone. A reset changes every ID, so every query is fetched again
 * before the mutation resolves, and nothing on the screen keeps showing the old data.
 */
export function useResetDemo() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () =>
      apiFetch("/api/demo/reset", NoContentSchema, { method: "POST" }),
    onSuccess: () => queryClient.invalidateQueries(),
  })
}

/**
 * After a change, or when an action showed that the screen was out of date: the board, the panel, the suggestions,
 * the free times, the change log and the scenario (the hint follows how far the example has got).
 */
export function refreshVisits(queryClient: QueryClient) {
  return Promise.all([
    queryClient.invalidateQueries({ queryKey: ["day"] }),
    queryClient.invalidateQueries({ queryKey: ["open-visits"] }),
    queryClient.invalidateQueries({ queryKey: ["substitutes"] }),
    queryClient.invalidateQueries({ queryKey: ["reschedule-options"] }),
    queryClient.invalidateQueries({ queryKey: ["events"] }),
    queryClient.invalidateQueries({ queryKey: ["scenario"] }),
  ])
}
