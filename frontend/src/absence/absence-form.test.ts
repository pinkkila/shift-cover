import { describe, expect, it } from "vitest"

import {
  AbsenceFormSchema,
  absenceSavedToast,
  blankValues,
  exampleValues,
  saveErrors,
} from "@/absence/absence-form"
import { ApiError } from "@/api/client"
import { errorMessage } from "@/lib/errors"

const VALID = {
  cleanerId: "15",
  startDate: "2026-12-01",
  endDate: "2026-12-01",
  type: "SICK_LEAVE",
}

/** The messages by field, in the order the schema reports them. */
function issues(form: Record<string, string>) {
  const result = AbsenceFormSchema.safeParse(form)
  return result.success
    ? []
    : result.error.issues.map((issue) => [issue.path.join("."), issue.message])
}

describe("the absence form", () => {
  it("turns a valid form into the request body", () => {
    expect(AbsenceFormSchema.parse(VALID)).toEqual({ ...VALID, cleanerId: 15 })
  })

  it.each([
    ["one day", "2026-12-01", "2026-12-01"],
    ["14 days", "2026-12-01", "2026-12-14"],
    ["14 days over the turn of a month", "2026-11-25", "2026-12-08"],
  ])("allows %s", (_, startDate, endDate) => {
    expect(issues({ ...VALID, startDate, endDate })).toEqual([])
  })

  it("rejects 15 days", () => {
    expect(issues({ ...VALID, endDate: "2026-12-15" })).toEqual([
      ["endDate", "Poissaolo voi kestää enintään 14 päivää"],
    ])
  })

  it("rejects 15 days across the new year", () => {
    expect(
      issues({ ...VALID, startDate: "2026-12-25", endDate: "2027-01-08" })
    ).toEqual([["endDate", "Poissaolo voi kestää enintään 14 päivää"]])
  })

  it("rejects an end before the start", () => {
    expect(issues({ ...VALID, endDate: "2026-11-30" })).toEqual([
      ["endDate", "Päättymispäivä ei voi olla ennen alkamispäivää"],
    ])
  })

  it("shows every problem at once, the range included", () => {
    expect(
      issues({
        cleanerId: "",
        startDate: "2026-12-02",
        endDate: "2026-12-01",
        type: "",
      })
    ).toEqual([
      ["cleanerId", "Valitse siivooja"],
      ["type", "Valitse poissaolon tyyppi"],
      ["endDate", "Päättymispäivä ei voi olla ennen alkamispäivää"],
    ])
  })

  it("asks for real dates and checks no range without them", () => {
    expect(issues({ ...VALID, startDate: "", endDate: "2026-02-30" })).toEqual([
      ["startDate", "Valitse alkamispäivä"],
      ["endDate", "Valitse päättymispäivä"],
    ])
  })

  it.each(["MATERNITY_LEAVE", "sick_leave"])(
    "rejects the unknown type %j",
    (type) => {
      expect(issues({ ...VALID, type })).toEqual([
        ["type", "Valitse poissaolon tyyppi"],
      ])
    }
  )
})

describe("the values the form opens with", () => {
  it("starts from the board's date, with the cleaner and the type still to choose", () => {
    expect(blankValues("2026-12-03")).toEqual({
      cleanerId: "",
      startDate: "2026-12-03",
      endDate: "2026-12-03",
      type: "",
    })
  })

  it('fills in the example for "Aloita esimerkki", ready to save as it is', () => {
    const values = exampleValues({ cleanerId: 15, date: "2026-12-01" })

    expect(AbsenceFormSchema.parse(values)).toEqual({
      cleanerId: 15,
      startDate: "2026-12-01",
      endDate: "2026-12-01",
      type: "SICK_LEAVE",
    })
  })
})

describe("the toast after saving", () => {
  it.each([
    [4, "Avoimiksi merkittiin 4 käyntiä."],
    [1, "Avoimeksi merkittiin 1 käynti."],
    [0, "Siivoojalla ei ole käyntejä poissaolon aikana."],
  ])("says how many visits were left open: %i", (count, description) => {
    expect(absenceSavedToast(count)).toEqual({
      title: "Poissaolo tallennettu.",
      description,
    })
  })
})

describe("where a failed save shows", () => {
  it("puts the server's field errors next to their fields", () => {
    const error = new ApiError({
      status: 400,
      code: "VALIDATION_FAILED",
      errors: [
        {
          field: "type",
          code: "NotNull",
          message: "Poissaolon tyyppi on pakollinen",
        },
      ],
    })

    expect(saveErrors(error)).toEqual({
      fields: [{ name: "type", message: "Poissaolon tyyppi on pakollinen" }],
      form: [],
    })
  })

  it("shows a 422's violations above the buttons", () => {
    const error = new ApiError({
      status: 422,
      code: "RULE_VIOLATION",
      violations: [
        { code: "DATE_IN_PAST", message: "Mennyttä päivää ei voi muuttaa" },
      ],
    })

    expect(saveErrors(error)).toEqual({
      fields: [],
      form: ["Mennyttä päivää ei voi muuttaa"],
    })
  })

  it.each([
    ["an overlapping absence", 409, "ABSENCE_EXISTS"],
    ["a cleaner gone after a reset", 404, "NOT_FOUND"],
    [
      "a field error for a field the form doesn't have",
      400,
      "VALIDATION_FAILED",
    ],
    ["no connection", null, "NETWORK_ERROR"],
  ])("shows the code's message for %s", (_, status, code) => {
    const error = new ApiError({
      status,
      code,
      errors: [{ field: "reason", code: "Size", message: "Liian pitkä" }],
    })

    expect(saveErrors(error)).toEqual({
      fields: [],
      form: [errorMessage(code)],
    })
  })

  it("leaves a server error to its toast", () => {
    expect(
      saveErrors(
        new ApiError({ status: 500, code: "INTERNAL_ERROR", errorId: "3f2a" })
      )
    ).toEqual({ fields: [], form: [] })
  })
})
