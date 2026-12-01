import { describe, expect, it } from "vitest"

import {
  HOURS,
  SLOT_COUNT,
  minutesOfDay,
  timelineColumns,
} from "@/board/timeline-layout"

describe("the timeline", () => {
  it("runs from 8:00 to 17:00 in 108 five-minute columns", () => {
    expect(SLOT_COUNT).toBe(108)
    expect(HOURS).toEqual([8, 9, 10, 11, 12, 13, 14, 15, 16])
  })

  it.each([
    ["00:00", 0],
    ["08:30", 510],
    ["23:59", 1439],
  ])("reads %s as %d minutes", (time, minutes) => {
    expect(minutesOfDay(time)).toBe(minutes)
  })

  it.each(["8:30", "08:30:00", "", "abc"])("refuses %j", (time) => {
    expect(() => minutesOfDay(time)).toThrow("Not an HH:mm time")
  })

  it.each([
    ["08:00", "09:00", { start: 1, end: 13 }],
    ["08:30", "10:30", { start: 7, end: 31 }],
    ["16:00", "17:00", { start: 97, end: 109 }],
    // Clipped to the timeline, or left out when nothing is left.
    ["07:30", "09:00", { start: 1, end: 13 }],
    ["16:30", "18:00", { start: 103, end: 109 }],
    ["17:00", "18:00", null],
  ])("places %s-%s on grid lines %o", (start, end, columns) => {
    expect(timelineColumns(start, end)).toEqual(columns)
  })
})
