import { describe, expect, it } from "vitest"

import {
  ChangeLogSchema,
  DayBoardSchema,
  OpenVisitsSchema,
  SubstitutesSchema,
  VisitChangeSchema,
} from "@/api/schemas"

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

describe("the suggestions and the answer of a change", () => {
  it("read what the server sends for the scenario's visit 1", () => {
    const substitutes = {
      eligible: [
        {
          cleaner: { id: 37, firstName: "Bea" },
          reasons: [
            { code: "VISITED_BEFORE", text: "Käynyt asiakkaalla 2 kertaa" },
            { code: "DISTANCE", text: "2,8 km kotoa" },
            { code: "DAY_LOAD", text: "2 muuta käyntiä samana päivänä" },
          ],
        },
      ],
      blocked: [
        {
          cleaner: { id: 40, firstName: "Eero" },
          blockers: [
            { code: "OVERLAP", message: "Päällekkäin toisen käynnin kanssa" },
            { code: "PET_RESTRICTION", message: "Ei koirakohteita" },
          ],
        },
      ],
    }
    const reassigned = {
      id: 3864,
      version: 2,
      date: "2026-11-30",
      startTime: "08:00",
      status: "SCHEDULED",
      assignedCleaner: { id: 37, firstName: "Bea" },
      customerMessage: {
        firstName: "Liisa",
        phone: "040 000 0001",
        text: "Hei Liisa! Vakiosiivoojasi on estynyt ma 30.11. Käyntisi klo 8.00 hoitaa tuuraajana Bea.",
      },
    }

    expect(SubstitutesSchema.parse(substitutes)).toEqual(substitutes)
    expect(VisitChangeSchema.parse(reassigned)).toEqual(reassigned)
  })

  it("rejects a suggestion without its reasons", () => {
    expect(
      SubstitutesSchema.safeParse({
        eligible: [{ cleaner: { id: 37, firstName: "Bea" } }],
        blocked: [],
      }).success
    ).toBe(false)
  })
})

describe("the change log", () => {
  it("reads what the server sends", () => {
    const log = {
      events: [
        {
          id: 12,
          createdDate: "2026-12-01",
          createdTime: "16:05",
          summary: "Poissaolo: Aino 1.12. Avoimiksi merkittiin 4 käyntiä.",
          boardDate: "2026-12-01",
        },
      ],
    }

    expect(ChangeLogSchema.parse(log)).toEqual(log)
  })

  it("rejects a time that isn't the server's wall-clock HH:mm", () => {
    expect(
      ChangeLogSchema.safeParse({
        events: [
          {
            id: 12,
            createdDate: "2026-12-01",
            createdTime: "2026-12-01T14:05:00Z",
            summary: "Muutos",
            boardDate: "2026-12-01",
          },
        ],
      }).success
    ).toBe(false)
  })
})
