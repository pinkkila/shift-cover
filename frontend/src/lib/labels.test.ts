import { describe, expect, it } from "vitest"

import { keyHandlingLabel, keyHint, petsLabel } from "@/lib/labels"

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

describe("key handling", () => {
  it.each([
    [
      "AT_OFFICE",
      "Avain toimistolla",
      "Tuuraaja hakee vara-avaimen toimistolta.",
    ],
    ["CUSTOMER_HOME", "Asiakas kotona", "Asiakas avaa oven tuuraajalle."],
    ["KEY_BOX", "Avainboksi", "Tuuraaja saa avainboksin koodin erikseen."],
  ] as const)(
    "names %s and what it means for a tuuraaja",
    (type, label, hint) => {
      expect(keyHandlingLabel(type)).toBe(label)
      expect(keyHint(type)).toBe(hint)
    }
  )
})
