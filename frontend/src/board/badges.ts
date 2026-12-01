import type { DayBoard } from "@/api/schemas"

type BoardVisit = DayBoard["cleaners"][number]["visits"][number]

/** The shadcn Badge variants the board uses. */
export type BadgeVariant = "default" | "secondary" | "destructive" | "outline"

export type BoardBadge = { label: string; variant: BadgeVariant }

/**
 * On a cleaner's name. Never the absence type: the board shows "Poissa" for every kind of absence. An outline, because
 * the absence is the reason; the open visits it leaves are the work, and they carry the strong colour.
 */
export const ABSENT_BADGE: BoardBadge = { label: "Poissa", variant: "outline" }

/**
 * A cleaner's row without visits, so it doesn't look like missing data. "Nothing agreed" is true on any day, also a
 * past one and for an absent cleaner, so it needs no rule; "käyntejä", not "aikoja", which could read as working hours.
 */
export const NO_VISITS = "Ei sovittuja käyntejä."

/** On a past day, next to the board's date and in the visit dialog: the same sentence in both. */
export const PAST_DAY = "Mennyttä päivää ei voi muuttaa."

/**
 * The visit's badge, or none for an ordinary visit. The label is the information; the colour only repeats it. The
 * status wins: an open or cancelled visit doesn't also say "Tuuraaja".
 */
export function visitBadge(
  visit: Pick<BoardVisit, "status" | "substitute">
): BoardBadge | null {
  switch (visit.status) {
    case "NEEDS_REASSIGNMENT":
      return { label: "Avoin", variant: "destructive" }
    case "CANCELLED":
      return { label: "Peruttu", variant: "outline" }
    case "SCHEDULED":
      return visit.substitute
        ? { label: "Tuuraaja", variant: "secondary" }
        : null
  }
}
