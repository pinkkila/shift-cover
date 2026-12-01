import { describe, expect, it } from "vitest"

import { type Hint, scenarioHint } from "@/board/hint"

const TUESDAY = "2026-12-01"

function text(hint: Hint): string {
  return hint.parts.map((part) => part.text).join("")
}

describe("the Kokeile näin hint", () => {
  it("asks for Aino's sick leave on the scenario date, with Aloita esimerkki", () => {
    const hint = scenarioHint({ date: TUESDAY, state: "NOT_STARTED" })

    expect(text(hint)).toBe(
      "Ilmoita Ainon sairauspoissaolo päivälle ti 1.12. ja katso, miten hänen käyntinsä jaetaan."
    )
    expect(hint.showStart).toBe(true)
  })

  it("names the day on a weekend too, when the scenario date is the next Monday, never 'tänään'", () => {
    // On Saturday 5.12. the scenario date is Monday 7.12.
    const hint = scenarioHint({ date: "2026-12-07", state: "NOT_STARTED" })

    expect(text(hint)).toContain("päivälle ma 7.12. ")
    expect(text(hint)).not.toContain("tänään")
  })

  it("says the absence is reported once it is, without the button", () => {
    const hint = scenarioHint({ date: TUESDAY, state: "IN_PROGRESS" })

    expect(text(hint)).toBe(
      "Ainon poissaolo on jo ilmoitettu. Jatka avoimista käynneistä tai aloita alusta painamalla Nollaa demo."
    )
    expect(hint.showStart).toBe(false)
  })

  it("says every visit is handled, with Muutosloki as a link", () => {
    const hint = scenarioHint({ date: TUESDAY, state: "COMPLETED" })

    expect(text(hint)).toBe(
      "Kaikki Ainon käynnit on hoidettu. Katso Muutosloki tai nollaa demo ja kokeile uudelleen."
    )
    expect(hint.parts.filter((part) => part.link)).toEqual([
      { text: "Muutosloki", link: "log" },
    ])
    expect(hint.showStart).toBe(false)
  })
})
