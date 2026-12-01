import { defineConfig, devices } from "@playwright/test"

/**
 * The end-to-end tests (`pnpm test:e2e`): the two main flows, at desktop width and at 375 px.
 *
 * Without `E2E_BASE_URL`, Playwright starts Vite and the backend itself, the backend with `./gradlew bootTestRun`,
 * which uses a throwaway Testcontainers database. Either one is reused if it is already running. With `E2E_BASE_URL`
 * (e.g. `http://localhost:8080` for `docker compose up`), it starts nothing and tests that URL instead. Never point it
 * at the deployed demo: every test resets the demo for everyone.
 */
const baseURL = process.env.E2E_BASE_URL

export default defineConfig({
  testDir: "./e2e",
  // Both projects share one backend, and every test changes the shared demo, so the tests run one at a time, each
  // from a fresh demo (see e2e/fixtures.ts).
  workers: 1,
  fullyParallel: false,
  forbidOnly: !!process.env.CI,
  reporter: [["list"], ["html", { open: "never" }]],
  use: {
    baseURL: baseURL ?? "http://localhost:5173",
    trace: "retain-on-failure",
  },
  projects: [
    { name: "desktop", use: { ...devices["Desktop Chrome"] } },
    {
      name: "phone",
      use: {
        browserName: "chromium",
        viewport: { width: 375, height: 667 },
        isMobile: true,
        hasTouch: true,
      },
    },
  ],
  webServer: baseURL
    ? undefined
    : [
        {
          name: "backend",
          command: "./gradlew bootTestRun",
          cwd: "../backend",
          url: "http://localhost:8080/actuator/health",
          reuseExistingServer: true,
          // Gradle compiles and Testcontainers starts Postgres first.
          timeout: 180_000,
          // Stops the app and lets Testcontainers remove its Postgres; without it, the process group is killed.
          gracefulShutdown: { signal: "SIGTERM", timeout: 10_000 },
        },
        {
          name: "frontend",
          // --strictPort: if 5173 is taken, fail instead of quietly moving to another port Playwright doesn't use.
          command: "pnpm dev --strictPort",
          url: "http://localhost:5173",
          reuseExistingServer: true,
        },
      ],
})
