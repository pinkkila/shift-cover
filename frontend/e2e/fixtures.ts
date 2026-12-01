import { type APIRequestContext, expect, test as base } from "@playwright/test"

/**
 * `test` with a fresh demo before every test, through the same reset as "Nollaa demo". The tests change the shared
 * data (reporting Aino's absence a second time would be a 409), and both projects use one backend.
 */
export const test = base.extend<{ freshDemo: void }>({
  freshDemo: [
    async ({ request }, use) => {
      const reset = await request.post("/api/demo/reset")
      expect(reset.status()).toBe(204)
      await use()
    },
    { auto: true },
  ],
})

export { expect }

/** The day the board opens on: today, or the next Monday on a weekend. Read from the server, like the app does. */
export async function scenarioDate(
  request: APIRequestContext
): Promise<string> {
  const response = await request.get("/api/demo/scenario")
  expect(response.ok()).toBe(true)
  const scenario = (await response.json()) as { date: string }
  return scenario.date
}
