import { describe, expect, it } from "vitest"

import { petsLabel } from "@/lib/labels"

describe("petsLabel", () => {
  it.each([
    [["DOG"], "Koira"],
    [["CAT"], "Kissa"],
    [["CAT", "DOG"], "Kissa ja koira"],
  ] as const)("names %j in Finnish", (pets, label) => {
    expect(petsLabel(pets)).toBe(label)
  })

  it("says nothing for a home without pets", () => {
    expect(petsLabel([])).toBeNull()
  })
})
