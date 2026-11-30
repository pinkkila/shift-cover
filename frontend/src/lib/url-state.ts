import { parseIsoDate } from "@/lib/dates"

// The board's state lives in the URL, so a reload keeps the day. Milestones 2-3 add `view=log` and the dialogs.

/** `?date=` if it is a real ISO date, otherwise null. */
export function dateFromSearch(search: string): string | null {
  const value = new URLSearchParams(search).get("date")
  return value !== null && parseIsoDate(value) !== null ? value : null
}

/** The day the board shows: `?date=` when valid, otherwise the scenario date from the server. */
export function boardDate(search: string, scenarioDate: string): string {
  return dateFromSearch(search) ?? scenarioDate
}

/** The URL with `?date=` set, keeping everything else. */
export function withDate(href: string, date: string): string {
  const url = new URL(href)
  url.searchParams.set("date", date)
  return url.toString()
}

/** Replaces the history entry, so Back leaves the board instead of stepping through every day viewed. */
export function replaceDateInUrl(date: string): void {
  window.history.replaceState(
    window.history.state,
    "",
    withDate(window.location.href, date)
  )
}
