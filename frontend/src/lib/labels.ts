import type { Pet } from "@/api/schemas"

// Finnish labels for the API's enum values. More come with the visit dialog (key handling).

const PETS: Record<Pet, string> = { DOG: "koira", CAT: "kissa" }

/** "Koira", "Kissa" or "Kissa ja koira", in the API's order; null for a home without pets. */
export function petsLabel(pets: readonly Pet[]): string | null {
  if (pets.length === 0) {
    return null
  }
  const text = pets.map((pet) => PETS[pet]).join(" ja ")
  return text.charAt(0).toUpperCase() + text.slice(1)
}
