import { describe, expect, it } from "vitest"

import { DayBoardSchema, OpenVisitsSchema } from "@/api/schemas"

/** A visit as the server sent it from the demo data (GET /api/day on the scenario date). */
const VISIT = {
  id: 3864,
  version: 0,
  date: "2026-12-01",
  startTime: "08:30",
  endTime: "10:30",
  status: "SCHEDULED",
  substitute: false,
  assignedCleaner: { id: 36, firstName: "Aino" },
  regularCleaner: { id: 36, firstName: "Aino" },
  customer: {
    firstName: "Liisa",
    lastName: "Virtanen",
    streetAddress: "Esimerkkikuja 4",
    postalCode: "00560",
    city: "Helsinki",
    keyHandling: "AT_OFFICE",
    notes: "Imuri eteisen kaapissa.",
    pets: ["DOG"],
  },
}

describe("the visit shape", () => {
  it("is the same in the day board and the open visits", () => {
    const board = {
      date: "2026-12-01",
      past: false,
      cleaners: [{ id: 36, firstName: "Aino", absent: false, visits: [VISIT] }],
    }

    expect(DayBoardSchema.parse(board).cleaners[0].visits[0]).toEqual(VISIT)
    expect(OpenVisitsSchema.parse({ visits: [VISIT] }).visits[0]).toEqual(VISIT)
  })

  it.each([
    [
      "an unknown key handling",
      { customer: { ...VISIT.customer, keyHandling: "UNDER_THE_MAT" } },
    ],
    ["a missing version", { version: undefined }],
    ["a negative version", { version: -1 }],
    ["a missing regular cleaner", { regularCleaner: undefined }],
  ])("rejects %s", (_, change) => {
    expect(
      OpenVisitsSchema.safeParse({ visits: [{ ...VISIT, ...change }] }).success
    ).toBe(false)
  })
})
