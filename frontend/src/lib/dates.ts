// Dates in this app are calendar dates ("2026-11-30"), not moments in time. Internally a date is a Date at UTC
// midnight, and every calculation and format uses UTC, so the device's time zone and daylight saving never move a
// date by a day. A string is never parsed with `new Date(string)`, which reads a bare date as UTC but a date-time
// as local time.

const ISO_DATE = /^(\d{4})-(\d{2})-(\d{2})$/
const HH_MM = /^(\d{2}):(\d{2})$/

const dayFormat = new Intl.DateTimeFormat("fi-FI", {
  weekday: "short",
  day: "numeric",
  month: "numeric",
  year: "numeric",
  timeZone: "UTC",
})

const shortDayFormat = new Intl.DateTimeFormat("fi-FI", {
  weekday: "short",
  day: "numeric",
  month: "numeric",
  timeZone: "UTC",
})

const timeFormat = new Intl.DateTimeFormat("fi-FI", {
  hour: "numeric",
  minute: "2-digit",
  timeZone: "UTC",
})

/** A UTC-midnight Date for "YYYY-MM-DD", or null if the string isn't a real calendar date. */
export function parseIsoDate(value: string): Date | null {
  const match = ISO_DATE.exec(value)
  if (!match) {
    return null
  }
  const year = Number(match[1])
  const month = Number(match[2])
  const day = Number(match[3])
  const date = new Date(Date.UTC(year, month - 1, day))
  // Date.UTC rolls an impossible date over (2026-02-30 becomes 2.3.), so a real date is one that comes back as is.
  const isReal =
    date.getUTCFullYear() === year &&
    date.getUTCMonth() === month - 1 &&
    date.getUTCDate() === day
  return isReal ? date : null
}

/** "YYYY-MM-DD" from a UTC-midnight Date. */
export function toIsoDate(date: Date): string {
  const year = String(date.getUTCFullYear()).padStart(4, "0")
  const month = String(date.getUTCMonth() + 1).padStart(2, "0")
  const day = String(date.getUTCDate()).padStart(2, "0")
  return `${year}-${month}-${day}`
}

export function addDays(isoDate: string, days: number): string {
  const date = requireIsoDate(isoDate)
  return toIsoDate(
    new Date(
      Date.UTC(
        date.getUTCFullYear(),
        date.getUTCMonth(),
        date.getUTCDate() + days
      )
    )
  )
}

export function isWeekend(isoDate: string): boolean {
  const weekday = requireIsoDate(isoDate).getUTCDay()
  return weekday === 0 || weekday === 6
}

/** "ma 30.11.2026" */
export function formatDay(isoDate: string): string {
  return dayFormat.format(requireIsoDate(isoDate))
}

/** "ma 30.11.", where the year is clear from the context (the open visits are from today on). */
export function formatShortDay(isoDate: string): string {
  return shortDayFormat.format(requireIsoDate(isoDate))
}

/** "8.30" from the API's "08:30". */
export function formatTime(hhmm: string): string {
  const match = HH_MM.exec(hhmm)
  if (!match) {
    throw new Error(`Not an HH:mm time: ${hhmm}`)
  }
  return timeFormat.format(
    new Date(Date.UTC(1970, 0, 1, Number(match[1]), Number(match[2])))
  )
}

/** "2 h", "1 h 30 min" or "45 min": how long a visit from `start` to `end` ("HH:mm", the same day) takes. */
export function formatDuration(start: string, end: string): string {
  const minutes = minuteOfDay(end) - minuteOfDay(start)
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  if (hours === 0) {
    return `${rest} min`
  }
  return rest === 0 ? `${hours} h` : `${hours} h ${rest} min`
}

function minuteOfDay(hhmm: string): number {
  const match = HH_MM.exec(hhmm)
  if (!match) {
    throw new Error(`Not an HH:mm time: ${hhmm}`)
  }
  return Number(match[1]) * 60 + Number(match[2])
}

/** For values that have already been validated, so an invalid one is a bug. */
function requireIsoDate(isoDate: string): Date {
  const date = parseIsoDate(isoDate)
  if (!date) {
    throw new Error(`Not an ISO date: ${isoDate}`)
  }
  return date
}
