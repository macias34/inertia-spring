import type { ReactNode } from 'react'
import { clearTheServerLog, explanationOf, useServerLog, type Call, type Exchange } from '../serverLog'
import { classes } from './ui'

const SLOW_CALL_MILLISECONDS = 1200

function inMilliseconds(milliseconds: number) {
  if (milliseconds < 0.1) return '<0.1 ms'
  return milliseconds < 10 ? `${milliseconds.toFixed(1)} ms` : `${Math.round(milliseconds)} ms`
}

function CallRow({ call }: { call: Call }) {
  const share = Math.min(call.milliseconds / SLOW_CALL_MILLISECONDS, 1)

  return (
    <li className="flex items-center gap-3">
      <span className={classes('truncate', call.failed ? 'text-danger' : 'text-fg-secondary')}>{call.name}</span>
      <span className="ml-auto h-0.75 w-16 shrink-0 overflow-hidden rounded-full bg-control">
        <span
          className={classes('block h-full rounded-full', call.failed ? 'bg-danger' : 'bg-accent')}
          style={{ width: `${Math.max(share * 100, 5)}%` }}
        />
      </span>
      <span className="w-14 shrink-0 text-right text-fg-quaternary tabular-nums">
        {call.failed ? 'failed' : inMilliseconds(call.milliseconds)}
      </span>
    </li>
  )
}

function Detail({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex gap-3">
      <dt className="w-7 shrink-0 text-micro text-fg-quaternary">{label}</dt>
      <dd className="min-w-0 flex-1">
        <ul className="space-y-0.5 font-mono text-micro text-fg-quaternary">{children}</ul>
      </dd>
    </div>
  )
}

function ExchangeRow({ exchange }: { exchange: Exchange }) {
  const { method, path, calls } = exchange
  const headers = Object.entries(exchange.headers)

  return (
    <li className="animate-arrive px-4 py-3">
      <p className="truncate font-mono text-micro text-fg">
        <span className="font-medium text-fg-tertiary">{method}</span> {path}
      </p>
      <p className="mt-1 text-mini text-fg-tertiary text-pretty">{explanationOf(exchange)}</p>
      <dl className="mt-2 space-y-1.5">
        <Detail label="Sent">
          {headers.map(([name, value]) => (
            <li key={name} className="wrap-anywhere">
              {name}: <span className="text-fg-secondary">{value}</span>
            </li>
          ))}
          {headers.length === 0 && <li>no Inertia headers</li>}
        </Detail>
        <Detail label="Ran">
          {calls.map((call, index) => (
            <CallRow key={index} call={call} />
          ))}
          {calls.length === 0 && <li>No query ran</li>}
        </Detail>
      </dl>
    </li>
  )
}

export default function ServerLog() {
  const exchanges = useServerLog()

  return (
    <section aria-label="Requests" className="flex min-h-0 flex-col">
      <header className="flex h-11 shrink-0 items-center justify-between border-b border-line pr-2 pl-4">
        <h2 className="flex items-center gap-2 font-medium">
          <span className="size-1.5 rounded-full bg-success" />
          Requests
        </h2>
        <button
          type="button"
          onClick={clearTheServerLog}
          className="focus-ring rounded-control px-2 py-1 text-mini text-fg-tertiary transition-colors hover:bg-white/5 hover:text-fg"
        >
          Clear
        </button>
      </header>
      <ol data-testid="server-log" className="min-h-0 flex-1 divide-y divide-line overflow-y-auto">
        {exchanges.map((exchange) => (
          <ExchangeRow key={exchange.id} exchange={exchange} />
        ))}
        {exchanges.length === 0 && (
          <li className="px-4 py-3 text-fg-quaternary">Requests show up here as you use the page.</li>
        )}
      </ol>
    </section>
  )
}
