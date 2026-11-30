import { z } from "zod"

// The API contract, checked at runtime: if the server ever answers something else, the UI shows a generic error
// instead of crashing on `undefined`. Dates are "YYYY-MM-DD" and times "HH:mm" strings (decision 8).

const isoDate = z.iso.date()
const hhmm = z.iso.time({ precision: -1 })

export const ProblemDetailSchema = z.object({
  type: z.string(),
  title: z.string(),
  status: z.number().int(),
  detail: z.string(),
  code: z.string(),
  errorId: z.string().nullish(),
  errors: z
    .array(
      z.object({
        field: z.string().nullable(),
        code: z.string(),
        message: z.string().nullable(),
      })
    )
    .optional(),
})

export const DayBoardSchema = z.object({
  date: isoDate,
  cleaners: z.array(
    z.object({
      id: z.number().int(),
      firstName: z.string(),
      absent: z.boolean(),
      visits: z.array(
        z.object({
          id: z.number().int(),
          startTime: hhmm,
          endTime: hhmm,
          status: z.enum(["SCHEDULED", "NEEDS_REASSIGNMENT", "CANCELLED"]),
          substitute: z.boolean(),
          customer: z.object({
            firstName: z.string(),
            lastName: z.string(),
            pets: z.array(z.enum(["DOG", "CAT"])),
          }),
        })
      ),
    })
  ),
})

export const ScenarioSchema = z.object({
  cleanerId: z.number().int(),
  cleanerFirstName: z.string(),
  date: isoDate,
})

export type ProblemDetail = z.infer<typeof ProblemDetailSchema>
export type DayBoard = z.infer<typeof DayBoardSchema>
export type Scenario = z.infer<typeof ScenarioSchema>
