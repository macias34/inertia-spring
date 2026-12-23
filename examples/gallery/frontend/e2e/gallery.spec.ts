import { expect, test, type Locator, type Page } from '@playwright/test'
import { readFileSync } from 'node:fs'
import { exhibits } from '../src/gallery'

const exchanges = (page: Page) => page.getByTestId('server-log').locator('> li')

const latestExchange = (page: Page) => exchanges(page).first()

// The server sends the page as finished HTML, and buttons work only once React has taken it over. The log shows the
// first request at that moment.
async function open(page: Page, path: string, options?: Parameters<Page['goto']>[1]) {
  await page.goto(path, options)
  await expect(latestExchange(page)).toContainText('GET')
}

test('a controller answers HTML to a browser and JSON to a link', async ({ page }) => {
  await open(page, '/basics')
  await expect(page.getByText('Tidy the shed')).toBeVisible()

  await page.getByRole('button', { name: 'First visit' }).click()
  await expect(page.getByTestId('answer')).toContainText('<!DOCTYPE html>')

  await page.getByRole('button', { name: 'Visit from a link' }).click()
  await expect(page.getByTestId('answer')).toContainText('"component": "Basics"')
})

test('links keep the tab alive, and the shared user comes with each page', async ({ page }) => {
  await open(page, '/navigation/1')
  await page.evaluate(() => Object.assign(window, { sameTab: true }))

  await page.getByRole('link', { name: 'Note 2' }).click()

  await expect(page.getByRole('heading', { name: 'Call the dentist' })).toBeVisible()
  await expect(page.getByText('Ada Lovelace')).toBeVisible()
  expect(await page.evaluate(() => 'sameTab' in window)).toBe(true)
})

test('reloading one prop loads only that prop', async ({ page }) => {
  await open(page, '/partial-reload')
  const latestLoadedAt = await page.getByTestId('latest-loaded-at').textContent()
  const countLoadedAt = await page.getByTestId('count-loaded-at').textContent()

  await page.getByRole('button', { name: 'Reload count' }).click()

  await expect(page.getByTestId('count-loaded-at')).not.toHaveText(countLoadedAt ?? '')
  await expect(page.getByTestId('latest-loaded-at')).toHaveText(latestLoadedAt ?? '')
  await expect(latestExchange(page)).toContainText('X-Inertia-Partial-Data: count')
  await expect(latestExchange(page)).toContainText('The page asks for count only.')
  await expect(latestExchange(page)).toContainText('notes.count()')
  await expect(latestExchange(page)).not.toContainText('notes.latest()')
})

test('an optional prop is loaded when the page asks for it', async ({ page }) => {
  await open(page, '/optional')
  await expect(latestExchange(page)).toContainText('notes.count()')
  await expect(latestExchange(page)).not.toContainText('notes.longest()')

  await page.getByRole('button', { name: 'Find it' }).click()

  await expect(page.getByRole('heading', { name: 'Ideas for the talk' })).toBeVisible()
  await expect(latestExchange(page)).toContainText('notes.longest()')
})

test('deferred props follow the page, and one that fails breaks only its own card', async ({ page }) => {
  await open(page, '/deferred')
  await expect(page.getByText('Tidy the shed')).toBeVisible()
  await expect(page.getByText('appointment')).toHaveCount(0)

  await expect(page.getByText('The forecast failed to load.')).toBeVisible()
  await expect(page.getByText('appointment')).toBeVisible()
  await expect(exchanges(page)).toHaveCount(3)
})

test('scrolling adds the next notes to those already there', async ({ page }) => {
  await open(page, '/infinite-scroll')
  const list = page.getByTestId('notes')
  await expect(list.getByText('Tidy the shed')).toBeVisible()

  await expect(async () => {
    await list.evaluate((element) => element.scrollTo(0, element.scrollHeight))
    await expect(page.getByText('40 of 40')).toBeVisible({ timeout: 300 })
  }).toPass()

  await expect(list.getByRole('listitem')).toHaveCount(40)
  await expect(list.getByText('That was the last one.')).toBeVisible()
})

test('a once prop is loaded on the first page only', async ({ page }) => {
  await open(page, '/once/1')
  await expect(latestExchange(page)).toContainText('notes.topics()')
  await expect(latestExchange(page)).toContainText('no Inertia headers')

  await page.getByRole('link', { name: 'Page 2' }).click()

  await expect(page.getByText('Topics on page 2')).toBeVisible()
  await expect(page.getByText('Garden')).toBeVisible()
  await expect(latestExchange(page)).toContainText('/once/2')
  await expect(latestExchange(page)).toContainText('X-Inertia-Except-Once-Props: topics')
  await expect(latestExchange(page)).not.toContainText('notes.topics()')
})

test('the log lists each request once and the newest first, even when the page finishes loading late', async ({ page }) => {
  await page.route('**/*.woff2', async (route) => {
    await new Promise((resolve) => setTimeout(resolve, 2000))
    await route.continue()
  })
  await open(page, '/navigation/1', { waitUntil: 'commit' })
  await expect(exchanges(page)).toHaveCount(1)

  await page.getByRole('link', { name: 'Note 2' }).click()
  await expect(latestExchange(page)).toContainText('/navigation/2')
  await page.waitForLoadState('load')
  await page.waitForTimeout(300)

  await expect(exchanges(page)).toHaveCount(2)
  await expect(latestExchange(page)).toContainText('/navigation/2')
})

test('a form shows its errors, then saves and says so once', async ({ page }) => {
  await open(page, '/form')
  await page.getByLabel('Text').fill('One chapter a day.')
  await page.getByRole('button', { name: 'Save note' }).click()

  await expect(page.getByText('Give the note a title.', { exact: true })).toBeVisible()
  await expect(page.getByLabel('Text')).toHaveValue('One chapter a day.')
  await expect(exchanges(page).nth(1)).toContainText('No query ran')

  await page.getByLabel('Title').fill('Learn Kotlin')
  await page.getByRole('button', { name: 'Save note' }).click()

  await expect(page.getByRole('status')).toContainText('Saved as note')
  await expect(exchanges(page).nth(1)).toContainText('notes.save()')

  await page.reload()
  await expect(page.getByRole('status')).toHaveCount(0)
})

test('typing is validated on the server and saves nothing', async ({ page }) => {
  await open(page, '/live-validation')
  const rows = page.getByText(/\d+ notes in the database/)
  const rowsBefore = await rows.textContent()

  await page.getByLabel('Name').pressSequentially('Al')
  await expect(page.getByRole('alert')).toHaveText('Use at least 3 letters.')

  await page.getByLabel('Name').pressSequentially('an')
  await expect(page.getByLabel('Name is fine')).toBeVisible()
  await expect(latestExchange(page)).toContainText('Precognition-Validate-Only: name')
  await expect(latestExchange(page)).toContainText('The handler does not run.')
  await expect(latestExchange(page)).toContainText('No query ran')

  await page.reload()
  await expect(rows).toHaveText(rowsBefore ?? '')
})

test('a sent invitation leaves an empty form without check marks', async ({ page }) => {
  await open(page, '/live-validation')
  await page.getByLabel('Name').pressSequentially('Alan')
  await expect(page.getByLabel('Name is fine')).toBeVisible()
  await page.getByLabel('Email').pressSequentially('alan@example.com')
  await expect(page.getByLabel('Email is fine')).toBeVisible()

  await page.getByRole('button', { name: 'Send invitation' }).click()

  await expect(page.getByRole('status')).toContainText('Invited Alan')
  await expect(page.getByLabel('Name', { exact: true })).toHaveValue('')
  await expect(page.getByLabel('Name is fine')).toBeHidden()
  await expect(page.getByLabel('Email is fine')).toBeHidden()
})

test('the server renders the page, unless the route asks for the browser', async ({ page }) => {
  await open(page, '/ssr')

  await expect(page.getByTestId('Rendered on the server')).toContainText('<h1>HTML before any JavaScript</h1>')
  await expect(page.getByTestId('Rendered in the browser')).toContainText('Empty until the JavaScript')
})

test('J and K move through the gallery, but not while typing', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'Inertia for Spring' })).toBeVisible()
  await page.waitForLoadState('networkidle')

  await page.keyboard.press('j')
  await expect(page).toHaveURL(/basics/)
  await page.keyboard.press('j')
  await expect(page).toHaveURL(/navigation/)
  await page.keyboard.press('k')
  await expect(page).toHaveURL(/basics/)

  await open(page, '/form')
  await page.getByLabel('Title').pressSequentially('jk')
  await expect(page).toHaveURL(/form/)
  await expect(page.getByLabel('Title')).toHaveValue('jk')
})

test('the arrows lead through the gallery while the sidebar is hidden', async ({ page }) => {
  await open(page, '/partial-reload')
  await page.getByRole('button', { name: 'Hide sidebar' }).click()

  await page.getByRole('link', { name: 'Next: Optional' }).click()
  await expect(page).toHaveURL(/optional/)
  await page.getByRole('link', { name: 'Next: Deferred' }).click()
  await expect(page).toHaveURL(/deferred/)

  await expect(page.getByText('5 / 10')).toBeVisible()
  await expect(page.getByRole('link', { name: 'Next: Infinite scroll' })).toBeVisible()
  await expect(page.getByRole('navigation', { name: 'Gallery' })).toBeHidden()

  await page.keyboard.press('ArrowLeft')
  await expect(page).toHaveURL(/optional/)
})

test('the sidebar hides, stays hidden on the next page and leaves its room to the code', async ({ page }) => {
  await open(page, '/partial-reload')
  const sidebar = page.getByRole('navigation', { name: 'Gallery' })
  const code = page.getByRole('region', { name: 'Code' })
  const widthOf = async (locator: Locator) => (await locator.boundingBox())?.width ?? 0
  const codeBefore = await widthOf(code)
  const exampleBefore = await widthOf(page.getByRole('main'))

  await page.getByRole('button', { name: 'Hide sidebar' }).click()
  await expect(sidebar).toBeHidden()
  expect(await widthOf(code)).toBeGreaterThan(codeBefore + 200)
  expect(await widthOf(page.getByRole('main'))).toBe(exampleBefore)

  await page.keyboard.press('j')
  await expect(page).toHaveURL(/optional/)
  await expect(sidebar).toBeHidden()

  await page.keyboard.press('[')
  await expect(sidebar).toBeVisible()
  await expect(page.getByRole('button', { name: 'Hide sidebar' })).toBeVisible()
})

test('the code is above the requests', async ({ page }) => {
  await open(page, '/deferred')
  const code = await page.getByRole('region', { name: 'Code' }).boundingBox()
  const requests = await page.getByRole('region', { name: 'Requests' }).boundingBox()

  expect(code?.y).toBeLessThan(requests?.y ?? 0)
})

test('every page takes over the HTML of the server without an error', async ({ page }) => {
  const errors: string[] = []
  page.on('console', (message) => message.type() === 'error' && errors.push(message.text()))
  page.on('pageerror', (error) => errors.push(error.message))

  for (const { path } of [{ path: '/' }, ...exhibits]) {
    await page.goto(path)
    await page.waitForLoadState('networkidle')
  }

  expect(errors).toEqual([])
})

test('the React pages hold the idea only, and leave looks and state to components', () => {
  for (const { page } of exhibits) {
    const source = readFileSync(new URL(`../../${page.path}`, import.meta.url), 'utf8')

    expect(source, page.path).not.toMatch(/className|useState|useEffect/)
    expect(source.trim().split('\n').length, page.path).toBeLessThanOrEqual(35)
  }
})

test('a page shows its controller and its React page, and the folders they are in', async ({ page }) => {
  await open(page, '/deferred')
  const code = page.getByRole('region', { name: 'Code' })
  const controller = code.getByRole('tab', { name: 'Controller' })
  const reactPage = code.getByRole('tab', { name: 'React page' })

  await expect(controller).toContainText('src/main/kotlin/…/pages/DeferredProps.kt')
  await expect(reactPage).toContainText('frontend/src/Pages/DeferredProps.tsx')
  await expect(code.getByRole('tabpanel')).toContainText('class DeferredProps(private val notes: Notes)')

  await code.getByRole('button', { name: '"DeferredProps"' }).click()

  await expect(reactPage).toHaveAttribute('aria-selected', 'true')
  await expect(code.getByRole('tabpanel')).toContainText("import { Deferred, router } from '@inertiajs/react'")
})

test('nothing is cut off on a laptop or a phone', async ({ page }) => {
  const cutOff: string[] = []

  for (const { path } of exhibits) {
    await page.goto(path)
    await page.waitForLoadState('networkidle')
    for (const width of [1440, 1100, 390]) {
      await page.setViewportSize({ width, height: 800 })
      const texts = await page.locator('main *').evaluateAll((elements) =>
        elements
          .filter((element) => {
            const { overflowX, textOverflow } = getComputedStyle(element)
            const hidesTheRest = overflowX === 'hidden' && textOverflow !== 'ellipsis'
            return hidesTheRest && element.scrollWidth > element.clientWidth
          })
          .map((element) => element.textContent?.slice(0, 30)),
      )
      cutOff.push(...texts.map((text) => `${path} at ${width}: ${text}`))
    }
  }

  expect(cutOff).toEqual([])
})

test('the built files are compressed and stay in the browser, the pages do not', async ({ page, request }) => {
  await page.goto('/basics')
  const script = await page.locator('script[src*="/build/assets/"]').getAttribute('src')

  const builtFile = (await request.get(script ?? '')).headers()
  expect(builtFile['content-encoding']).toBe('gzip')
  expect(builtFile['cache-control']).toContain('max-age=31536000')
  expect(builtFile['cache-control']).toContain('immutable')

  const visit = (await request.get('/basics')).headers()
  expect(visit['cache-control'] ?? '').not.toContain('max-age')
})
