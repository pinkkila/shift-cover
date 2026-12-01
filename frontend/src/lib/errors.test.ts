import { describe, expect, it } from "vitest"

// The backend's error catalogue itself, read as text: a code added there without a message here fails this test.
import problemTypeSource from "../../../backend/src/main/java/com/pinkkila/backend/shared/web/ProblemType.java?raw"
import { ApiError } from "@/api/client"
import {
  BACKEND_ERROR_CODES,
  FRONTEND_ERROR_CODES,
  errorMessage,
  serverErrorToast,
} from "@/lib/errors"

describe("errorMessage", () => {
  it("knows exactly the backend's ProblemType codes", () => {
    const backendCodes = [
      ...problemTypeSource.matchAll(/^ {4}([A-Z_]+)\(HttpStatus\./gm),
    ].map((match) => match[1])

    expect(backendCodes).toHaveLength(11)
    expect([...BACKEND_ERROR_CODES].sort()).toEqual(backendCodes.sort())
  })

  it.each([...BACKEND_ERROR_CODES, ...FRONTEND_ERROR_CODES])(
    "has a Finnish message for %s",
    (code) => {
      expect(errorMessage(code)).toMatch(/[A-ZÅÄÖ].+\.$/)
    }
  )

  it("gives the generic message for a code it doesn't know", () => {
    expect(errorMessage("SOMETHING_NEW")).toBe(errorMessage("INTERNAL_ERROR"))
    expect(errorMessage("toString")).toBe(errorMessage("INTERNAL_ERROR"))
  })
})

describe("serverErrorToast", () => {
  it("gives a server error the generic message and its error ID", () => {
    const error = new ApiError({
      status: 500,
      code: "INTERNAL_ERROR",
      errorId: "3f2a9c1e",
    })

    expect(serverErrorToast(error)).toEqual({
      title: errorMessage("INTERNAL_ERROR"),
      description: "Virhetunnus: 3f2a9c1e",
    })
  })

  it("leaves the ID out when the answer had none (e.g. a 502 page from the proxy)", () => {
    expect(
      serverErrorToast(new ApiError({ status: 502, code: "INTERNAL_ERROR" }))
    ).toEqual({ title: errorMessage("INTERNAL_ERROR"), description: undefined })
  })

  it.each([
    ["a 409", new ApiError({ status: 409, code: "VERSION_CONFLICT" })],
    ["a 422", new ApiError({ status: 422, code: "RULE_VIOLATION" })],
    [
      "a network failure",
      new ApiError({ status: null, code: "NETWORK_ERROR" }),
    ],
    ["an error that isn't from the API", new Error("bug")],
  ])("leaves %s to the dialog that took the action", (_, error) => {
    expect(serverErrorToast(error)).toBeNull()
  })
})
