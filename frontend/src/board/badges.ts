import type { DayBoard } from "@/api/schemas"

type BoardVisit = DayBoard["cleaners"][number]["visits"][number]

/** The shadcn Badge variants the board uses. */
export type BadgeVariant = "default" | "secondary" | "destructive" | "outline"

export type BoardBadge = { label: string; variant: BadgeVariant }

/** On a cleaner's name. Never the absence type: the board shows "Poissa" for every kind of absence. */
export const ABSENT_BADGE: BoardBadge = { label: "Poissa", variant: "default" }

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
