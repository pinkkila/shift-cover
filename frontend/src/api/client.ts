import type { z } from "zod"

import { ProblemDetailSchema, type ProblemDetail } from "@/api/schemas"

type FieldError = NonNullable<ProblemDetail["errors"]>[number]
type Violation = NonNullable<ProblemDetail["violations"]>[number]

/** Every failed API call ends up as one of these, so the UI handles errors in one way. */
export class ApiError extends Error {
  /** The HTTP status, or null when no response arrived. */
  readonly status: number | null
  /** A backend `ProblemType` code, or NETWORK_ERROR / INVALID_RESPONSE. */
  readonly code: string
  readonly detail: string | null
  /** The server's request ID, shown to the user with a 500 so it can be found in the logs. */
  readonly errorId: string | null
  /** Field-level messages of a 400 VALIDATION_FAILED. */
  readonly errors: FieldError[]
  /** The broken rules of a 422 RULE_VIOLATION, each with its Finnish message. */
  readonly violations: Violation[]

  constructor(init: {
    status: number | null
    code: string
    detail?: string | null
    errorId?: string | null
    errors?: FieldError[]
    violations?: Violation[]
  }) {
    super(init.status === null ? init.code : `${init.code} (${init.status})`)
    this.name = "ApiError"
    this.status = init.status
    this.code = init.code
    this.detail = init.detail ?? null
    this.errorId = init.errorId ?? null
    this.errors = init.errors ?? []
    this.violations = init.violations ?? []
  }
}

/**
 * Fetches a path of the API and checks the answer against its Zod schema. Resolves with the parsed data, or rejects
 * with an `ApiError`.
 */
export async function apiFetch<T>(
  path: string,
  schema: z.ZodType<T>,
  init?: RequestInit
): Promise<T> {
  let response: Response
  try {
    response = await fetch(path, {
      ...init,
      headers: { Accept: "application/json", ...init?.headers },
    })
  } catch (error) {
    // A cancelled request (TanStack Query aborts the ones it no longer needs) isn't an error to show.
    if (init?.signal?.aborted) {
      throw error
    }
    throw new ApiError({ status: null, code: "NETWORK_ERROR" })
  }

  if (!response.ok) {
    throw await errorFrom(response)
  }

  const parsed = schema.safeParse(await response.json().catch(() => undefined))
  if (!parsed.success) {
    throw new ApiError({ status: response.status, code: "INVALID_RESPONSE" })
  }
  return parsed.data
}

/**
 * Our backend answers every error with a ProblemDetail. Anything else came from somewhere in between, e.g. a 502
 * page from Caddy while the app restarts: a 5xx is then INTERNAL_ERROR, the rest INVALID_RESPONSE.
 */
async function errorFrom(response: Response): Promise<ApiError> {
  const problem = ProblemDetailSchema.safeParse(
    await response.json().catch(() => undefined)
  )
  if (!problem.success) {
    return new ApiError({
      status: response.status,
      code: response.status >= 500 ? "INTERNAL_ERROR" : "INVALID_RESPONSE",
    })
  }
  return new ApiError({
    status: response.status,
    code: problem.data.code,
    detail: problem.data.detail,
    errorId: problem.data.errorId,
    errors: problem.data.errors,
    violations: problem.data.violations,
  })
}
