import { describe, expect, it } from "vitest"

import { ApiError } from "@/api/client"
import { errorMessage } from "@/lib/errors"
import {
  canReassign,
  reassignedToast,
  visitErrorAction,
} from "@/visit/visit-dialog"

describe("canReassign", () => {
  it.each([
    ["an open visit", "NEEDS_REASSIGNMENT", false, true],
    ["a visit with a tuuraaja", "SCHEDULED", true, true],
    ["a visit with its vakiosiivooja", "SCHEDULED", false, false],
    ["a cancelled visit", "CANCELLED", false, false],
    ["a cancelled visit that had a tuuraaja", "CANCELLED", true, false],
  ] as const)(
    "asks for suggestions for %s: %s",
    (_, status, substitute, expected) => {
      expect(canReassign({ status, substitute }, false)).toBe(expected)
    }
  )

  it.each([
    ["an open visit", "NEEDS_REASSIGNMENT", false],
    ["a visit with a tuuraaja", "SCHEDULED", true],
  ] as const)(
    "never on a past day, not even for %s",
    (_, status, substitute) => {
      expect(canReassign({ status, substitute }, true)).toBe(false)
    }
  )
})

describe("reassignedToast", () => {
  it("names the new tuuraaja without inflecting the name", () => {
    expect(reassignedToast("Bea")).toEqual({ title: "Bea on nyt tuuraaja." })
  })
})

describe("visitErrorAction", () => {
  it.each(["VERSION_CONFLICT", "SCHEDULE_CONFLICT"])(
    "refetches on a 409 %s and shows its message",
    (code) => {
      expect(visitErrorAction(new ApiError({ status: 409, code }))).toEqual({
        kind: "show",
        refetch: true,
        message: errorMessage(code),
        details: [],
      })
    }
  )

  it("refetches on a 422 and shows every broken rule", () => {
    const error = new ApiError({
      status: 422,
      code: "RULE_VIOLATION",
      violations: [
        { code: "CLEANER_ABSENT", message: "Poissa" },
        { code: "PET_RESTRICTION", message: "Ei koirakohteita" },
      ],
    })

    expect(visitErrorAction(error)).toEqual({
      kind: "show",
      refetch: true,
      message: errorMessage("RULE_VIOLATION"),
      details: ["Poissa", "Ei koirakohteita"],
    })
  })

  it("closes the dialog on a 404, refetches and says the demo may have been reset", () => {
    expect(
      visitErrorAction(new ApiError({ status: 404, code: "NOT_FOUND" }))
    ).toEqual({
      kind: "close",
      toast: {
        title: "Käyntiä ei löytynyt.",
        description: "Demo on ehkä nollattu, joten näkymä päivitettiin.",
      },
    })
  })

  it.each([500, 502])(
    "adds nothing to a %s: its toast with the error ID already tells",
    (status) => {
      expect(
        visitErrorAction(new ApiError({ status, code: "INTERNAL_ERROR" }))
      ).toEqual({ kind: "none" })
    }
  )

  it.each([
    [
      "a network failure",
      new ApiError({ status: null, code: "NETWORK_ERROR" }),
    ],
    [
      "a 400",
      new ApiError({ status: 400, code: "VALIDATION_FAILED", errors: [] }),
    ],
    [
      "an answer that can't be read",
      new ApiError({ status: 200, code: "INVALID_RESPONSE" }),
    ],
  ])("only shows a message for %s", (_, error) => {
    expect(visitErrorAction(error)).toEqual({
      kind: "show",
      refetch: false,
      message: errorMessage(error.code),
      details: [],
    })
  })

  it("shows the generic message for an error that isn't from the API", () => {
    expect(visitErrorAction(new TypeError("boom"))).toEqual({
      kind: "show",
      refetch: false,
      message: errorMessage("INTERNAL_ERROR"),
      details: [],
    })
  })
})
