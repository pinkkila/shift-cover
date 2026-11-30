import { describe, expect, it } from "vitest"

// The backend's error catalogue itself, read as text: a code added there without a message here fails this test.
import problemTypeSource from "../../../backend/src/main/java/com/pinkkila/backend/shared/web/ProblemType.java?raw"
import {
  BACKEND_ERROR_CODES,
  FRONTEND_ERROR_CODES,
  errorMessage,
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
