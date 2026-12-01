import type { ChangeLogEntry } from "@/api/schemas"
import { formatShortDay, formatTime } from "@/lib/dates"

// Muutosloki's rules, as plain functions so they are tested without a browser.

/** The server lists at most this many changes, the newest (`ChangeLogQuery.NEWEST`). */
export const LOG_LIMIT = 100

/** When the change was made: "ti 1.12. klo 16.03". */
export function entryTime(
  entry: Pick<ChangeLogEntry, "createdDate" | "createdTime">
): string {
  return `${formatShortDay(entry.createdDate)} klo ${formatTime(entry.createdTime)}`
}

/** A full list may leave older changes out, so the view says so. */
export function isFull(entries: readonly unknown[]): boolean {
  return entries.length >= LOG_LIMIT
}
