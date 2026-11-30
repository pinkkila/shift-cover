import { describe, expect, it } from "vitest"

import {
  HOURS,
  SLOT_COUNT,
  minutesOfDay,
  timelineColumns,
} from "@/board/timeline-layout"

describe("the timeline", () => {
  it("runs from 7:00 to 18:00 in 132 five-minute columns", () => {
    expect(SLOT_COUNT).toBe(132)
    expect(HOURS).toEqual([7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17])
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
    ["07:00", "08:00", { start: 1, end: 13 }],
    ["08:30", "10:30", { start: 19, end: 43 }],
    ["17:00", "18:00", { start: 121, end: 133 }],
    // Clipped to the timeline, or left out when nothing is left.
    ["06:30", "08:00", { start: 1, end: 13 }],
    ["17:30", "19:00", { start: 127, end: 133 }],
    ["18:00", "19:00", null],
  ])("places %s-%s on grid lines %o", (start, end, columns) => {
    expect(timelineColumns(start, end)).toEqual(columns)
  })
})
