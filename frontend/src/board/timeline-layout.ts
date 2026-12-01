// The desktop timeline is a CSS grid from 8:00 to 17:00 in 5-minute columns: the working hours, outside which no
// visit can be (the backend's OUTSIDE_WORKING_HOURS), so no width goes to hours that are always empty.

export const DAY_START_MINUTES = 8 * 60
export const DAY_END_MINUTES = 17 * 60
export const SLOT_MINUTES = 5
export const SLOT_COUNT = (DAY_END_MINUTES - DAY_START_MINUTES) / SLOT_MINUTES

/** The full hours whose label starts a column group: 8 … 16. */
export const HOURS = Array.from(
  { length: (DAY_END_MINUTES - DAY_START_MINUTES) / 60 },
  (_, index) => DAY_START_MINUTES / 60 + index
)

const HH_MM = /^(\d{2}):(\d{2})$/

/** Minutes since midnight from the API's "HH:mm", parsed by hand like every date and time in the app. */
export function minutesOfDay(hhmm: string): number {
  const match = HH_MM.exec(hhmm)
  if (!match) {
    throw new Error(`Not an HH:mm time: ${hhmm}`)
  }
  return Number(match[1]) * 60 + Number(match[2])
}

/**
 * The grid lines (1-based, as in `grid-column: start / end`) a visit covers, clipped to 8:00-17:00. Null when the
 * visit falls completely outside the timeline.
 */
export function timelineColumns(
  startTime: string,
  endTime: string
): { start: number; end: number } | null {
  const start = Math.max(minutesOfDay(startTime), DAY_START_MINUTES)
  const end = Math.min(minutesOfDay(endTime), DAY_END_MINUTES)
  if (end <= start) {
    return null
  }
  return {
    start: Math.floor((start - DAY_START_MINUTES) / SLOT_MINUTES) + 1,
    end: Math.ceil((end - DAY_START_MINUTES) / SLOT_MINUTES) + 1,
  }
}
