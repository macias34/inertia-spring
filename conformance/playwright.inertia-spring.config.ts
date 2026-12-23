import { defineConfig, devices } from '@playwright/test'
import { readFileSync } from 'fs'
import { join } from 'path'

// The config of inertiajs/inertia v3.11.0 (playwright.config.ts), with the inertia-spring conformance server as the web
// server and the spec files listed in conformance/skipped-specs.txt ignored. With SSR=true it runs only
// ssr.spec.ts and starts their two SSR servers first, as their config does; scripts/run-specs.sh builds the SSR bundles.
// scripts/run-specs.sh copies this file into the checkout and runs it from there.

declare const process: {
  env: {
    CI?: boolean
    PACKAGE?: 'vue3' | 'react' | 'svelte'
    INERTIA_CHECKOUT?: string
    CONFORMANCE_DIR?: string
    SSR?: 'true'
  }
  platform: string
}

const conformanceDir = process.env.CONFORMANCE_DIR

if (!conformanceDir) {
  throw new Error('Run the specs through conformance/scripts/run-specs.sh')
}

const adapter = process.env.PACKAGE || 'react'
const runsInCI = !!process.env.CI
const runsOnMac = process.platform === 'darwin'
const ssrEnabled = process.env.SSR === 'true'

const adapterPorts = { vue3: 13715, react: 13716, svelte: 13717 }
const ssrAutoPorts = { vue3: 13718, react: 13719, svelte: 13720 }
const port = adapterPorts[adapter]
const url = `http://localhost:${port}`

const skippedSpecs = readFileSync(join(conformanceDir, 'skipped-specs.txt'), 'utf8')
  .split('\n')
  .map((line) => line.replace(/#.*/, '').trim())
  .filter((file) => file !== '')
  .map((file) => `**/tests/${file}`)

const conformanceServer = {
  command: join(conformanceDir, 'build/install/conformance/bin/conformance'),
  // The server prints its banner once it has warmed up its JVM, so the first specs do not race a cold server.
  // A server some other run left on the port (for example their Express server) makes the start fail.
  wait: { stdout: /INERTIA-SPRING CONFORMANCE SERVER/ },
  reuseExistingServer: false,
  env: {
    PORT: String(port),
    PACKAGE: adapter,
    INERTIA_CHECKOUT: process.env.INERTIA_CHECKOUT || process.cwd(),
  },
  stdout: 'pipe' as const,
  stderr: 'pipe' as const,
}

// Their SSR servers, unchanged: the bundles that their build:ssr and build:ssr-auto scripts write.
const ssrServers = [
  {
    command: `node packages/${adapter}/test-app/dist/ssr.js`,
    url: 'http://localhost:13714/health',
    reuseExistingServer: false,
  },
  {
    command: `node packages/${adapter}/test-app/dist/ssr-auto.js`,
    url: `http://localhost:${ssrAutoPorts[adapter]}/health`,
    reuseExistingServer: false,
  },
]

const projects = [
  {
    name: 'chromium',
    use: { ...devices['Desktop Chrome'] },
  },
  {
    name: 'webkit',
    use: { ...devices['Desktop Safari'] },
    timeout: 15 * 1000,
  },
  {
    name: 'firefox',
    use: { ...devices['Desktop Firefox'] },
  },
]

export default defineConfig({
  testDir: './tests',
  ...(ssrEnabled ? { testMatch: 'ssr.spec.ts' } : { testIgnore: [...skippedSpecs, '**/tests/ssr.spec.ts'] }),
  fullyParallel: true,
  forbidOnly: runsInCI,
  retries: runsInCI ? 2 : 0,
  workers: runsInCI ? (runsOnMac ? 2 : 3) : undefined,
  use: {
    baseURL: url,
    trace: 'on-first-retry',
    screenshot: 'only-on-failure',
  },
  timeout: 5 * 1000,
  projects,
  webServer: ssrEnabled ? [...ssrServers, conformanceServer] : conformanceServer,
})
