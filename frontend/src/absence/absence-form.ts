import { z } from "zod"

import { ApiError } from "@/api/client"
import type { Scenario } from "@/api/schemas"
import { addDays, parseIsoDate } from "@/lib/dates"
import { errorMessage } from "@/lib/errors"

// The absence form's rules, as plain functions so they are tested without a browser. The form mirrors the server's
// rules for fast feedback; the server checks them again, and also what the form can't know (a start in the past,
// an absence already reported).

/** In the main plan's order. Only the type is asked, never a reason. */
export const ABSENCE_TYPES = [
  { value: "SICK_LEAVE", label: "Sairauspoissaolo" },
  { value: "CHILD_CARE_LEAVE", label: "Tilapäinen hoitovapaa" },
  { value: "VACATION", label: "Loma" },
  { value: "OTHER", label: "Muu poissaolo" },
] as const

/** Both dates included. A longer absence would change the contract's vakiosiivooja instead. */
export const MAX_ABSENCE_DAYS = 14

const TYPE_VALUES = ABSENCE_TYPES.map((type) => type.value) as [
  (typeof ABSENCE_TYPES)[number]["value"],
  ...(typeof ABSENCE_TYPES)[number]["value"][],
]

const isIsoDate = (value: unknown) =>
  typeof value === "string" && parseIsoDate(value) !== null

/** The range is checked only when both dates are real dates. */
const bothDates = ({ value }: { value: unknown }) => {
  const form = value as { startDate?: unknown; endDate?: unknown }
  return isIsoDate(form.startDate) && isIsoDate(form.endDate)
}

/**
 * The form holds strings, as the inputs do; the parsed result is the request body. `when` lets the range checks run
 * even while another field is still empty, so every problem shows at once.
 */
export const AbsenceFormSchema = z
  .object({
    cleanerId: z
      .string()
      .regex(/^[1-9]\d*$/, "Valitse siivooja")
      .transform(Number),
    startDate: z.string().refine(isIsoDate, "Valitse alkamispäivä"),
    endDate: z.string().refine(isIsoDate, "Valitse päättymispäivä"),
    type: z
      .string()
      .pipe(z.enum(TYPE_VALUES, { error: "Valitse poissaolon tyyppi" })),
  })
  .refine((form) => form.endDate >= form.startDate, {
    path: ["endDate"],
    message: "Päättymispäivä ei voi olla ennen alkamispäivää",
    when: bothDates,
  })
  .refine(
    (form) =>
      form.endDate < form.startDate ||
      form.endDate <= addDays(form.startDate, MAX_ABSENCE_DAYS - 1),
    {
      path: ["endDate"],
      message: `Poissaolo voi kestää enintään ${MAX_ABSENCE_DAYS} päivää`,
      when: bothDates,
    }
  )

export type AbsenceFormInput = z.input<typeof AbsenceFormSchema>
export type AbsenceFormFieldName = keyof AbsenceFormInput

/** "Ilmoita poissaolo": one day, the board's date, with the cleaner and the type still to choose. */
export function blankValues(boardDate: string): AbsenceFormInput {
  return { cleanerId: "", startDate: boardDate, endDate: boardDate, type: "" }
}

/**
 * "Aloita esimerkki": the scenario cleaner's sick leave on the scenario date. Only filled in: the supervisor still
 * saves it.
 */
export function exampleValues(
  scenario: Pick<Scenario, "cleanerId" | "date">
): AbsenceFormInput {
  return {
    cleanerId: String(scenario.cleanerId),
    startDate: scenario.date,
    endDate: scenario.date,
    type: "SICK_LEAVE",
  }
}

/** The toast after saving. Names are never inflected, so it says the count, not whose visits. */
export function absenceSavedToast(openedVisits: number): {
  title: string
  description: string
} {
  const description =
    openedVisits === 0
      ? "Siivoojalla ei ole käyntejä poissaolon aikana."
      : openedVisits === 1
        ? "Avoimeksi merkittiin 1 käynti."
        : `Avoimiksi merkittiin ${openedVisits} käyntiä.`
  return { title: "Poissaolo tallennettu.", description }
}

const FIELD_NAMES: readonly string[] = [
  "cleanerId",
  "startDate",
  "endDate",
  "type",
] satisfies AbsenceFormFieldName[]

/**
 * Where a failed save shows: the server's field errors next to their fields, everything else above the buttons.
 * A server error (5xx) already has its toast with the error ID, so the form adds nothing.
 */
export function saveErrors(error: unknown): {
  fields: { name: AbsenceFormFieldName; message: string }[]
  form: string[]
} {
  if (!(error instanceof ApiError)) {
    return { fields: [], form: [errorMessage("INTERNAL_ERROR")] }
  }
  if (error.status !== null && error.status >= 500) {
    return { fields: [], form: [] }
  }
  const fields = error.errors.flatMap((fieldError) =>
    fieldError.field !== null &&
    FIELD_NAMES.includes(fieldError.field) &&
    fieldError.message
      ? [
          {
            name: fieldError.field as AbsenceFormFieldName,
            message: fieldError.message,
          },
        ]
      : []
  )
  if (fields.length > 0) {
    return { fields, form: [] }
  }
  if (error.violations.length > 0) {
    return { fields: [], form: error.violations.map((v) => v.message) }
  }
  return { fields: [], form: [errorMessage(error.code)] }
}
