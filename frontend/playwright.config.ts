import { defineConfig } from '@playwright/test'

export default defineConfig({
    testDir: './apps/ontoaxis-web/e2e',
    workers: 1,
    retries: 0,
    reporter: 'line',
    use: {
        baseURL: process.env.ONTOAXIS_TEST_BASE_URL || 'http://localhost:5175',
        channel: 'chrome',
        trace: 'off',
        screenshot: 'off',
        video: 'off',
    },
})
