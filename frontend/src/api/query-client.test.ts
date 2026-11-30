import { describe, expect, it } from "vitest"

import { ApiError } from "@/api/client"
import { shouldRetry } from "@/api/query-client"

describe("shouldRetry", () => {
  it.each([
    ["a 400", new ApiError({ status: 400, code: "MALFORMED_REQUEST" })],
    ["a 404", new ApiError({ status: 404, code: "NOT_FOUND" })],
    [
      "a 200 that didn't match",
      new ApiError({ status: 200, code: "INVALID_RESPONSE" }),
    ],
  ])("never retries %s", (_, error) => {
    expect(shouldRetry(0, error)).toBe(false)
  })

  it.each([
    ["a 500", new ApiError({ status: 500, code: "INTERNAL_ERROR" })],
    [
      "a 502 from the proxy",
      new ApiError({ status: 502, code: "INTERNAL_ERROR" }),
    ],
    [
      "a network failure",
      new ApiError({ status: null, code: "NETWORK_ERROR" }),
    ],
  ])("retries %s once", (_, error) => {
    expect(shouldRetry(0, error)).toBe(true)
    expect(shouldRetry(1, error)).toBe(false)
  })
})
