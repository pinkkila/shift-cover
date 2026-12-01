import { z } from "zod"

import { ApiError } from "@/api/client"
import { parseIsoDate } from "@/lib/dates"

// The move form's rules, as plain functions so they are tested without a browser. The form checks only that a date
// and a time are given; the server checks the rest, also what the form can't know: the date against today, and the
// vakiosiivooja's day.

/** "HH:mm", as `<input type="time">` gives it and as the API takes it. */
const HH_MM = /^([01]\d|2[0-3]):[0-5]\d$/

/** The form holds strings, as the inputs do; the parsed result is the move's date and start time. */
export const MoveFormSchema = z.object({
  date: z.string().refine((value) => parseIsoDate(value) !== null, {
    message: "Valitse päivä",
  }),
  startTime: z.string().regex(HH_MM, "Valitse aika"),
})

export type MoveFormInput = z.input<typeof MoveFormSchema>

export type MoveFieldError = {
  name: keyof MoveFormInput
  message: string
}

/** The server's field errors of a 400 that belong next to the form's two fields. */
export function moveFieldErrors(error: unknown): MoveFieldError[] {
  if (!(error instanceof ApiError)) {
    return []
  }
  return error.errors.flatMap((fieldError) =>
    (fieldError.field === "date" || fieldError.field === "startTime") &&
    fieldError.message
      ? [{ name: fieldError.field, message: fieldError.message }]
      : []
  )
}
