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
  /** Only on a 422: the broken rules, each with the Finnish message the supervisor sees. */
  violations: z
    .array(z.object({ code: z.string(), message: z.string() }))
    .optional(),
})

const CleanerNameSchema = z.object({
  id: z.number().int(),
  firstName: z.string(),
})

/**
 * One visit, the same in `/api/day` and `/api/open-visits`, so the visit dialog opens from the board or the panel
 * alike. `version` goes back with every change, so a stale screen gets a 409.
 */
export const VisitSchema = z.object({
  id: z.number().int(),
  version: z.number().int().nonnegative(),
  date: isoDate,
  startTime: hhmm,
  endTime: hhmm,
  status: z.enum(["SCHEDULED", "NEEDS_REASSIGNMENT", "CANCELLED"]),
  substitute: z.boolean(),
  assignedCleaner: CleanerNameSchema,
  regularCleaner: CleanerNameSchema,
  customer: z.object({
    firstName: z.string(),
    lastName: z.string(),
    streetAddress: z.string(),
    postalCode: z.string(),
    city: z.string(),
    keyHandling: z.enum(["AT_OFFICE", "CUSTOMER_HOME", "KEY_BOX"]),
    notes: z.string(),
    pets: z.array(z.enum(["DOG", "CAT"])),
  }),
})

/** `past`: the date is before today on the server's clock, so the visit dialog only shows information. */
export const DayBoardSchema = z.object({
  date: isoDate,
  past: z.boolean(),
  cleaners: z.array(
    z.object({
      id: z.number().int(),
      firstName: z.string(),
      absent: z.boolean(),
      visits: z.array(VisitSchema),
    })
  ),
})

/** Every open visit from today on, by date and start time. */
export const OpenVisitsSchema = z.object({
  visits: z.array(VisitSchema),
})

/** The 201 of `POST /api/absences`: the toast needs the number of visits left open. */
export const ReportAbsenceResponseSchema = z.object({
  absenceId: z.number().int(),
  affectedVisits: z.array(
    z.object({ id: z.number().int(), date: isoDate, startTime: hhmm })
  ),
})

/** A 204: no body, which `apiFetch` reads as undefined. Anything else is an unexpected answer. */
export const NoContentSchema = z.undefined()

/**
 * The example: whose absence it is about, on which date (the board's default day), and how far it has got, for the
 * "Kokeile näin" hint.
 */
export const ScenarioSchema = z.object({
  cleanerId: z.number().int(),
  cleanerFirstName: z.string(),
  date: isoDate,
  state: z.enum(["NOT_STARTED", "IN_PROGRESS", "COMPLETED"]),
})

/**
 * The suggestions for a visit (`GET /api/visits/{id}/substitutes`): the eligible cleaners best first, each with
 * their reasons, and the blocked ones with the rules that block them. The score stays on the server.
 */
export const SubstitutesSchema = z.object({
  eligible: z.array(
    z.object({
      cleaner: CleanerNameSchema,
      reasons: z.array(z.object({ code: z.string(), text: z.string() })),
    })
  ),
  blocked: z.array(
    z.object({
      cleaner: CleanerNameSchema,
      blockers: z.array(z.object({ code: z.string(), message: z.string() })),
    })
  ),
})

/** Free times for the visit's vakiosiivooja (`GET /api/visits/{id}/reschedule-options`), in time order. */
export const RescheduleOptionsSchema = z.object({
  slots: z.array(z.object({ date: isoDate, startTime: hhmm })),
})

/**
 * The answer of a change to a visit: the visit as it is now, and the message drafted for its customer, with whom to
 * send it to. The phone number comes only here, never with the board.
 */
export const VisitChangeSchema = z.object({
  id: z.number().int(),
  version: z.number().int().nonnegative(),
  date: isoDate,
  startTime: hhmm,
  status: VisitSchema.shape.status,
  assignedCleaner: CleanerNameSchema,
  customerMessage: z.object({
    firstName: z.string(),
    phone: z.string(),
    text: z.string(),
  }),
})

/**
 * Muutosloki (`GET /api/events`), the newest first. The times are the server's wall-clock values, so they are
 * formatted like every other date; `boardDate` is the day "Näytä päivä" opens.
 */
export const ChangeLogSchema = z.object({
  events: z.array(
    z.object({
      id: z.number().int(),
      createdDate: isoDate,
      createdTime: hhmm,
      summary: z.string(),
      boardDate: isoDate,
    })
  ),
})

export type ProblemDetail = z.infer<typeof ProblemDetailSchema>
export type Visit = z.infer<typeof VisitSchema>
export type Pet = Visit["customer"]["pets"][number]
export type KeyHandling = Visit["customer"]["keyHandling"]
export type DayBoard = z.infer<typeof DayBoardSchema>
export type OpenVisits = z.infer<typeof OpenVisitsSchema>
export type ReportAbsenceResponse = z.infer<typeof ReportAbsenceResponseSchema>
export type Scenario = z.infer<typeof ScenarioSchema>
export type ScenarioState = Scenario["state"]
export type Substitutes = z.infer<typeof SubstitutesSchema>
export type Slot = z.infer<typeof RescheduleOptionsSchema>["slots"][number]
export type VisitChange = z.infer<typeof VisitChangeSchema>
export type CustomerMessage = VisitChange["customerMessage"]
export type ChangeLogEntry = z.infer<typeof ChangeLogSchema>["events"][number]
