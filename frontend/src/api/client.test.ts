import { afterEach, describe, expect, it, vi } from "vitest"
import { z } from "zod"

import { ApiError, apiFetch } from "@/api/client"
import { NoContentSchema, ScenarioSchema } from "@/api/schemas"

const SCENARIO = {
  cleanerId: 15,
  cleanerFirstName: "Aino",
  date: "2026-11-30",
  state: "NOT_STARTED",
}

function respondWith(response: Response | Error) {
  vi.stubGlobal(
    "fetch",
    vi.fn(async () => {
      if (response instanceof Error) {
        throw response
      }
      return response
    })
  )
}

function json(body: unknown, status: number, contentType = "application/json") {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": contentType },
  })
}

/** The error apiFetch rejects with. */
async function failure(promise: Promise<unknown>): Promise<ApiError> {
  const error = await promise.then(
    () => {
      throw new Error("expected the call to fail")
    },
    (rejection: unknown) => rejection
  )
  expect(error).toBeInstanceOf(ApiError)
  return error as ApiError
}

afterEach(() => {
  vi.unstubAllGlobals()
})

describe("apiFetch", () => {
  it("resolves with data that matches the schema", async () => {
    respondWith(json(SCENARIO, 200))

    await expect(
      apiFetch("/api/demo/scenario", ScenarioSchema)
    ).resolves.toEqual(SCENARIO)
  })

  it("resolves a 204 with no body", async () => {
    respondWith(new Response(null, { status: 204 }))

    await expect(
      apiFetch("/api/demo/reset", NoContentSchema, { method: "POST" })
    ).resolves.toBeUndefined()
  })

  it("turns a ProblemDetail into an ApiError with its code, detail, errorId and errors", async () => {
    respondWith(
      json(
        {
          type: "https://shift-cover.pinkkila.com/problems/validation-failed",
          title: "Virheellinen pyyntö",
          status: 400,
          detail: "Tarkista lomakkeen tiedot.",
          code: "VALIDATION_FAILED",
          errorId: "3f2a9c1e-7b1d-4c55-9a0e-2d4b6f8e1a90",
          errors: [
            {
              field: "startDate",
              code: "NotNull",
              message: "Alkamispäivä on pakollinen",
            },
          ],
        },
        400,
        "application/problem+json"
      )
    )

    const error = await failure(apiFetch("/api/absences", ScenarioSchema))

    expect(error.status).toBe(400)
    expect(error.code).toBe("VALIDATION_FAILED")
    expect(error.detail).toBe("Tarkista lomakkeen tiedot.")
    expect(error.errorId).toBe("3f2a9c1e-7b1d-4c55-9a0e-2d4b6f8e1a90")
    expect(error.errors).toEqual([
      {
        field: "startDate",
        code: "NotNull",
        message: "Alkamispäivä on pakollinen",
      },
    ])
  })

  it("keeps a 422's violations with their Finnish messages", async () => {
    respondWith(
      json(
        {
          type: "https://shift-cover.pinkkila.com/problems/rule-violation",
          title: "Muutos rikkoo sääntöä",
          status: 422,
          detail: "Muutos ei ole mahdollinen. Syyt ovat violations-listassa.",
          code: "RULE_VIOLATION",
          errorId: "3f2a9c1e-7b1d-4c55-9a0e-2d4b6f8e1a90",
          violations: [
            { code: "DATE_IN_PAST", message: "Mennyttä päivää ei voi muuttaa" },
            { code: "PET_RESTRICTION", message: "Ei koirakohteita" },
          ],
        },
        422,
        "application/problem+json"
      )
    )

    const error = await failure(apiFetch("/api/absences", ScenarioSchema))

    expect(error.code).toBe("RULE_VIOLATION")
    expect(error.violations).toEqual([
      { code: "DATE_IN_PAST", message: "Mennyttä päivää ei voi muuttaa" },
      { code: "PET_RESTRICTION", message: "Ei koirakohteita" },
    ])
    expect(error.errors).toEqual([])
  })

  it("turns a 502 page from the proxy into a generic INTERNAL_ERROR", async () => {
    respondWith(
      new Response("<html><body>502 Bad Gateway</body></html>", {
        status: 502,
        headers: { "Content-Type": "text/html" },
      })
    )

    const error = await failure(
      apiFetch("/api/day?date=2026-11-30", ScenarioSchema)
    )

    expect(error.status).toBe(502)
    expect(error.code).toBe("INTERNAL_ERROR")
    expect(error.errorId).toBeNull()
  })

  it("turns a 4xx without a ProblemDetail into INVALID_RESPONSE", async () => {
    respondWith(new Response("Too large", { status: 413 }))

    const error = await failure(apiFetch("/api/absences", ScenarioSchema))

    expect(error.status).toBe(413)
    expect(error.code).toBe("INVALID_RESPONSE")
  })

  it("turns a failed connection into NETWORK_ERROR", async () => {
    respondWith(new TypeError("Failed to fetch"))

    const error = await failure(apiFetch("/api/demo/scenario", ScenarioSchema))

    expect(error.status).toBeNull()
    expect(error.code).toBe("NETWORK_ERROR")
  })

  it.each([
    ["a field of the wrong type", json({ ...SCENARIO, cleanerId: "15" }, 200)],
    [
      "a date with a time part",
      json({ ...SCENARIO, date: "2026-11-30T00:00:00" }, 200),
    ],
    [
      "a value this version doesn't know",
      json({ ...SCENARIO, state: "PAUSED" }, 200),
    ],
    ["a body that isn't JSON", new Response("ok", { status: 200 })],
  ])("turns a 200 with %s into INVALID_RESPONSE", async (_, response) => {
    respondWith(response)

    const error = await failure(apiFetch("/api/demo/scenario", ScenarioSchema))

    expect(error.status).toBe(200)
    expect(error.code).toBe("INVALID_RESPONSE")
  })

  it("passes a cancellation on as it is, not as a network error", async () => {
    const controller = new AbortController()
    controller.abort()
    const abort = new DOMException("Aborted", "AbortError")
    respondWith(abort)

    await expect(
      apiFetch("/api/demo/scenario", z.unknown(), { signal: controller.signal })
    ).rejects.toBe(abort)
  })
})
