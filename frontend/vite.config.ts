import { resolve } from "node:path"
import tailwindcss from "@tailwindcss/vite"
import react from "@vitejs/plugin-react"
// Vite's defineConfig with the types of the `test` options added.
import { configDefaults, defineConfig } from "vitest/config"

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: {
      "@": resolve(import.meta.dirname, "./src"),
    },
  },
  server: {
    // In development the API runs on Spring Boot. In the image, the backend serves the frontend on the same origin.
    proxy: { "/api": "http://localhost:8080" },
  },
  build: {
    // Our own size budget instead of Vite's generic 500 kB. Measured on 2026-12-01: 563 kB (176 kB gzipped), of
    // which about 500 kB are libraries the first screen already needs (react-dom 207 kB, Zod 84, Base UI 83,
    // react-hook-form 40, TanStack Query 35) and about 63 kB our own code. Splitting it wouldn't make the first load
    // smaller. The warning fires again if the bundle grows by more than about 35 kB.
    chunkSizeWarningLimit: 600,
  },
  test: {
    // The Playwright tests run with `pnpm test:e2e`, against the running app.
    exclude: [...configDefaults.exclude, "e2e/**"],
  },
})
