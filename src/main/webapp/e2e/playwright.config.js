import { defineConfig, devices } from '@playwright/test';

// Smoke tests for the generator UI. Run from this folder:
//   npm install && npm run setup   # one-time: deps + chromium browser
//   npm test                       # run the smoke suite
//
// The webServer block starts the Vite dev server. If a dev server is
// already running on :3000 it is reused instead of starting a new one.
const BASE = 'http://localhost:3000/';

export default defineConfig({
  testDir: './tests',
  fullyParallel: false,
  reporter: [['list'], ['html', { outputFolder: 'playwright-report', open: 'never' }]],
  use: {
    baseURL: BASE,
    screenshot: 'only-on-failure',
    trace: 'on-first-retry',
  },
  projects: [
    { name: 'chromium', use: { ...devices['Desktop Chrome'] } },
  ],
  webServer: {
    command: 'npm --prefix .. run dev',
    url: BASE,
    reuseExistingServer: true,
    timeout: 60_000,
  },
});
