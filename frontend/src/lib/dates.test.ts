import { describe, expect, it } from "vitest"

import {
  addDays,
  formatDay,
  formatDuration,
  formatShortDay,
  formatTime,
  isWeekend,
  parseIsoDate,
  toIsoDate,
} from "@/lib/dates"

describe("parseIsoDate", () => {
  it.each(["2026-11-30", "2024-02-29", "2026-12-31", "2027-01-01"])(
    "accepts the real date %s",
    (value) => {
      const date = parseIsoDate(value)
      expect(date).not.toBeNull()
      expect(toIsoDate(date!)).toBe(value)
    }
  )

  it.each([
    "2026-02-30",
    "2026-02-29",
    "2026-13-01",
    "2026-00-10",
    "2026-11-31",
    "2026-1-1",
    "30.11.2026",
    "2026-11-30T10:00",
    "",
    "abc",
  ])("rejects %j", (value) => {
    expect(parseIsoDate(value)).toBeNull()
  })
})

describe("addDays", () => {
  it.each([
    ["2026-11-30", 1, "2026-12-01"],
    ["2026-12-31", 1, "2027-01-01"],
    ["2027-01-01", -1, "2026-12-31"],
    ["2026-03-01", -1, "2026-02-28"],
    ["2024-03-01", -1, "2024-02-29"],
    // Daylight saving starts in Finland on 29.3.2026: still exactly one day.
    ["2026-03-29", 1, "2026-03-30"],
    ["2026-11-30", 7, "2026-12-07"],
  ])("%s %d -> %s", (date, days, expected) => {
    expect(addDays(date, days)).toBe(expected)
  })

  it("refuses a date that isn't real, instead of quietly rolling it over", () => {
    expect(() => addDays("2026-02-30", 1)).toThrow("Not an ISO date")
  })
})

describe("isWeekend", () => {
  it.each([
    ["2026-12-04", false],
    ["2026-12-05", true],
    ["2026-12-06", true],
    ["2026-12-07", false],
  ])("%s -> %s", (date, weekend) => {
    expect(isWeekend(date)).toBe(weekend)
  })
})

describe("formatting in Finnish", () => {
  it("formats a day with its weekday", () => {
    expect(formatDay("2026-11-30")).toBe("ma 30.11.2026")
    expect(formatDay("2027-01-01")).toBe("pe 1.1.2027")
    expect(formatShortDay("2026-11-30")).toBe("ma 30.11.")
    expect(formatShortDay("2026-12-01")).toBe("ti 1.12.")
  })

  it.each([
    ["08:30", "8.30"],
    ["14:05", "14.05"],
    ["00:00", "0.00"],
  ])("formats %s as %s", (time, formatted) => {
    expect(formatTime(time)).toBe(formatted)
  })
})

describe("formatDuration", () => {
  it.each([
    ["08:30", "10:30", "2 h"],
    ["10:45", "12:15", "1 h 30 min"],
    ["12:00", "12:45", "45 min"],
  ])("gives %s–%s as %s", (start, end, duration) => {
    expect(formatDuration(start, end)).toBe(duration)
  })
})
