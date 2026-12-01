import { describe, expect, it } from "vitest"

import { isPlainClick } from "@/lib/links"

const PLAIN = {
  button: 0,
  metaKey: false,
  ctrlKey: false,
  shiftKey: false,
  altKey: false,
}

describe("isPlainClick", () => {
  it("handles a plain left click in the app", () => {
    expect(isPlainClick(PLAIN)).toBe(true)
  })

  it.each([
    ["the middle button", { button: 1 }],
    ["Cmd", { metaKey: true }],
    ["Ctrl", { ctrlKey: true }],
    ["Shift", { shiftKey: true }],
    ["Alt", { altKey: true }],
  ])(
    "leaves a click with %s to the browser, e.g. for a new tab",
    (_, change) => {
      expect(isPlainClick({ ...PLAIN, ...change })).toBe(false)
    }
  )
})
