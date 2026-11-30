import { describe, expect, it } from "vitest"

import { boardDate, dateFromSearch, withDate } from "@/lib/url-state"

const SCENARIO_DATE = "2026-11-30"

describe("the board's date from the URL", () => {
  it("uses a valid ?date=", () => {
    expect(boardDate("?date=2026-12-02", SCENARIO_DATE)).toBe("2026-12-02")
  })

  it.each(["", "?view=log", "?date=", "?date=abc", "?date=2026-02-30"])(
    "falls back to the scenario date for %j",
    (search) => {
      expect(dateFromSearch(search)).toBeNull()
      expect(boardDate(search, SCENARIO_DATE)).toBe(SCENARIO_DATE)
    }
  )
})

describe("withDate", () => {
  it("sets the date and keeps the rest of the URL", () => {
    expect(
      withDate("https://example.com/?view=log&date=2026-11-30", "2026-12-01")
    ).toBe("https://example.com/?view=log&date=2026-12-01")
    expect(withDate("https://example.com/", "2026-12-01")).toBe(
      "https://example.com/?date=2026-12-01"
    )
  })
})
