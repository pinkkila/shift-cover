import { describe, expect, it } from "vitest"

import { visitBadge } from "@/board/badges"

// Only "Tuuraaja" can be seen in the browser in milestone 1: the seed has no absences and no open or cancelled
// visits. This test covers the rest.
describe("visitBadge", () => {
  it.each([
    ["SCHEDULED", false, null],
    ["SCHEDULED", true, { label: "Tuuraaja", variant: "secondary" }],
    ["NEEDS_REASSIGNMENT", false, { label: "Avoin", variant: "destructive" }],
    ["NEEDS_REASSIGNMENT", true, { label: "Avoin", variant: "destructive" }],
    ["CANCELLED", false, { label: "Peruttu", variant: "outline" }],
    ["CANCELLED", true, { label: "Peruttu", variant: "outline" }],
  ] as const)("%s, substitute %s -> %o", (status, substitute, badge) => {
    expect(visitBadge({ status, substitute })).toEqual(badge)
  })
})
