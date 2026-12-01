import { describe, expect, it } from "vitest"

import { entryTime, isFull, LOG_LIMIT } from "@/log/change-log"

describe("entryTime", () => {
  it("shows when the change was made in Finnish", () => {
    expect(entryTime({ createdDate: "2026-12-01", createdTime: "16:03" })).toBe(
      "ti 1.12. klo 16.03"
    )
  })

  it("shows a change made just after midnight on its own day", () => {
    expect(entryTime({ createdDate: "2026-12-02", createdTime: "00:30" })).toBe(
      "ke 2.12. klo 0.30"
    )
  })
})

describe("isFull", () => {
  it("says the list is full at the server's limit, when older changes may be left out", () => {
    expect(isFull(Array.from({ length: LOG_LIMIT - 1 }))).toBe(false)
    expect(isFull(Array.from({ length: LOG_LIMIT }))).toBe(true)
  })
})
