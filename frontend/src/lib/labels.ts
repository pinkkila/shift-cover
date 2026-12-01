import type { KeyHandling, Pet } from "@/api/schemas"

// Finnish labels for the API's enum values.

const PETS: Record<Pet, string> = { DOG: "koira", CAT: "kissa" }

const KEY_HANDLING: Record<KeyHandling, string> = {
  AT_OFFICE: "Avain toimistolla",
  CUSTOMER_HOME: "Asiakas kotona",
  KEY_BOX: "Avainboksi",
}

/**
 * What the key handling means for a tuuraaja. It isn't a scheduling rule, so it doesn't order the suggestions; the
 * supervisor sees it with them, to arrange the key.
 */
const KEY_HINTS: Record<KeyHandling, string> = {
  AT_OFFICE: "Tuuraaja hakee vara-avaimen toimistolta.",
  CUSTOMER_HOME: "Asiakas avaa oven tuuraajalle.",
  KEY_BOX: "Tuuraaja saa avainboksin koodin erikseen.",
}

export function keyHandlingLabel(keyHandling: KeyHandling): string {
  return KEY_HANDLING[keyHandling]
}

export function keyHint(keyHandling: KeyHandling): string {
  return KEY_HINTS[keyHandling]
}

/** "Koira", "Kissa" or "Kissa ja koira", in the API's order; null for a home without pets. */
export function petsLabel(pets: readonly Pet[]): string | null {
  if (pets.length === 0) {
    return null
  }
  const text = pets.map((pet) => PETS[pet]).join(" ja ")
  return text.charAt(0).toUpperCase() + text.slice(1)
}
