import { defineConfig } from "@playwright/test";

export default defineConfig({
  testDir: "./tests",
  timeout: 120_000,
  expect: { timeout: 12_000 },
  use: {
    baseURL: "http://127.0.0.1:5178",
    channel: process.env.PLAYWRIGHT_CHANNEL || undefined,
  },
  webServer: {
    command: "npm run dev -- --host 127.0.0.1 --port 5178 --strictPort --bypass-lock",
    env: {
      CHARGEHARBOUR_API_TARGET:
        process.env.CHARGEHARBOUR_API_TARGET || "http://127.0.0.1:18089",
    },
    url: "http://127.0.0.1:5178",
  },
});
