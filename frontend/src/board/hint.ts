import type { Scenario } from "@/api/schemas"
import { formatShortDay } from "@/lib/dates"

// The "Kokeile näin" hint, as plain functions so the texts are tested without a browser. The date comes from the
// scenario, never "tänään": on a weekend the scenario date is the next Monday.

/** A piece of the hint's first line. The one marked `log` is a link to Muutosloki. */
export type HintPart = { text: string; link?: "log" }

export type Hint = {
  /** What to try now, after "Kokeile näin:". */
  parts: HintPart[]
  /** "Aloita esimerkki", only before the example has started. */
  showStart: boolean
}

/** The second line, for the normal workflow, after "Kokeile myös:". The same in every state. */
export const TRY_ALSO = "avaa mikä tahansa käynti ja siirrä se toiseen aikaan."

/**
 * The hint for how far the example has got. "Ainon" is written as is: the example is always about Aino, and the rule
 * against inflecting names is about names the code doesn't know.
 */
export function scenarioHint(scenario: Pick<Scenario, "date" | "state">): Hint {
  switch (scenario.state) {
    case "NOT_STARTED":
      return {
        parts: [
          {
            text: `Ilmoita Ainon sairauspoissaolo päivälle ${formatShortDay(scenario.date)} ja katso, miten hänen käyntinsä jaetaan.`,
          },
        ],
        showStart: true,
      }
    case "IN_PROGRESS":
      return {
        parts: [
          {
            text: "Ainon poissaolo on jo ilmoitettu. Jatka avoimista käynneistä tai aloita alusta painamalla Nollaa demo.",
          },
        ],
        showStart: false,
      }
    case "COMPLETED":
      return {
        parts: [
          { text: "Kaikki Ainon käynnit on hoidettu. Katso " },
          { text: "Muutosloki", link: "log" },
          { text: " tai nollaa demo ja kokeile uudelleen." },
        ],
        showStart: false,
      }
  }
}
