import { describe, expect, it } from "vitest"

import { ApiError } from "@/api/client"
import { resetErrorMessage } from "@/demo/reset-demo"
import { errorMessage } from "@/lib/errors"

describe("a failed reset", () => {
  it("shows the message for no connection in the confirmation", () => {
    expect(
      resetErrorMessage(new ApiError({ status: null, code: "NETWORK_ERROR" }))
    ).toBe(errorMessage("NETWORK_ERROR"))
  })

  it("leaves a server error to its toast with the error ID", () => {
    expect(
      resetErrorMessage(
        new ApiError({ status: 500, code: "INTERNAL_ERROR", errorId: "3f2a" })
      )
    ).toBeNull()
  })

  it("shows the generic message for anything that isn't an API error", () => {
    expect(resetErrorMessage(new Error("boom"))).toBe(
      errorMessage("INTERNAL_ERROR")
    )
  })
})
