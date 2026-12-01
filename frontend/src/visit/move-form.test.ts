import { describe, expect, it } from "vitest"

import { ApiError } from "@/api/client"
import { MoveFormSchema, moveFieldErrors } from "@/visit/move-form"

describe("MoveFormSchema", () => {
  it("passes a date and a time on as the move's date and start time", () => {
    expect(
      MoveFormSchema.parse({ date: "2026-12-03", startTime: "09:00" })
    ).toEqual({ date: "2026-12-03", startTime: "09:00" })
  })

  it.each([
    ["no date", "", "Valitse päivä"],
    ["a date that doesn't exist", "2026-02-30", "Valitse päivä"],
  ])("refuses %s", (_, date, message) => {
    const result = MoveFormSchema.safeParse({ date, startTime: "09:00" })

    expect(result.success).toBe(false)
    expect(result.error?.issues).toEqual([
      expect.objectContaining({ path: ["date"], message }),
    ])
  })

  it.each(["", "9:00", "24:00", "09:60", "09:00:00"])(
    "refuses the time %j",
    (startTime) => {
      const result = MoveFormSchema.safeParse({ date: "2026-12-03", startTime })

      expect(result.error?.issues).toEqual([
        expect.objectContaining({
          path: ["startTime"],
          message: "Valitse aika",
        }),
      ])
    }
  )

  it("shows every missing field at once", () => {
    const result = MoveFormSchema.safeParse({ date: "", startTime: "" })

    expect(result.error?.issues.map((issue) => issue.path)).toEqual([
      ["date"],
      ["startTime"],
    ])
  })
})

describe("moveFieldErrors", () => {
  it("puts the server's field errors next to the date and the time", () => {
    const error = new ApiError({
      status: 400,
      code: "VALIDATION_FAILED",
      errors: [
        {
          field: "startTime",
          code: "NotNull",
          message: "Aloitusaika on pakollinen",
        },
        { field: "version", code: "NotNull", message: "Versio on pakollinen" },
      ],
    })

    expect(moveFieldErrors(error)).toEqual([
      { name: "startTime", message: "Aloitusaika on pakollinen" },
    ])
  })

  it.each([
    ["a 422", new ApiError({ status: 422, code: "RULE_VIOLATION" })],
    ["an error that isn't from the API", new TypeError("boom")],
  ])("has none for %s, which the section's message shows", (_, error) => {
    expect(moveFieldErrors(error)).toEqual([])
  })
})
