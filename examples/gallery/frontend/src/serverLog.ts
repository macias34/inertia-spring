import { useSyncExternalStore } from 'react'

export type Call = {
  name: string
  milliseconds: number
  failed: boolean
}

export type Exchange = {
  id: number
  method: string
  path: string
  headers: Record<string, string>
  calls: Call[]
}

const KEPT_EXCHANGES = 12

const withSpaces = (names: string) => names.replaceAll(',', ', ')

const nothingYet: Exchange[] = []

let exchanges = nothingYet
let isWatching = false
let exchangesSeen = 0
const listeners = new Set<() => void>()

function publish(next: Exchange[]) {
  exchanges = next
  listeners.forEach((listener) => listener())
}

function exchangesIn(entry: PerformanceResourceTiming): Exchange[] {
  const found: Exchange[] = []
  for (const { name, description, duration } of entry.serverTiming) {
    const current = found.at(-1)
    if (name === 'request') {
      const [method = '', path = ''] = description.split(' ')
      exchangesSeen += 1
      found.push({ id: exchangesSeen, method, path, headers: {}, calls: [] })
    } else if (name === 'header' && current) {
      const [header = '', value = ''] = description.split(': ')
      current.headers[header] = value
    } else if (current) {
      current.calls.push({ name: description, milliseconds: duration, failed: name === 'failed' })
    }
  }
  return found
}

function add(entries: PerformanceEntryList) {
  const arrived = entries.flatMap((entry) => exchangesIn(entry as PerformanceResourceTiming))
  if (arrived.length > 0) publish([...arrived.reverse(), ...exchanges].slice(0, KEPT_EXCHANGES))
}

export function explanationOf({ method, headers }: Exchange) {
  const fieldsToCheck = headers['Precognition-Validate-Only']
  const propsAskedFor = headers['X-Inertia-Partial-Data']
  const propsKept = headers['X-Inertia-Except-Once-Props']
  const theListScrolls = 'X-Inertia-Infinite-Scroll-Merge-Intent' in headers
  const comesFromAPage = 'X-Inertia' in headers

  if (fieldsToCheck) return `Only checks ${withSpaces(fieldsToCheck)}. The handler does not run.`
  if (theListScrolls) return 'The list asks for more. The browser adds the answer to the notes it has.'
  if (propsAskedFor) return `The page asks for ${withSpaces(propsAskedFor)} only. The browser keeps the other props.`
  if (propsKept) return `The browser already has ${withSpaces(propsKept)}, so the server skips it.`
  if (method === 'POST') return 'The form. The answer is a redirect to the page.'
  if (comesFromAPage) return 'A visit from inside the app. The answer is JSON with the props, not HTML.'
  return 'A plain browser visit. The answer is a whole HTML page.'
}

export function watchTheServer() {
  if (isWatching) return
  isWatching = true

  add(performance.getEntriesByType('navigation'))
  new PerformanceObserver((list) => add(list.getEntries())).observe({ type: 'resource', buffered: true })
}

export const clearTheServerLog = () => publish(nothingYet)

function subscribe(listener: () => void) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export const useServerLog = () =>
  useSyncExternalStore(
    subscribe,
    () => exchanges,
    () => nothingYet,
  )
