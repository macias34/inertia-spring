import type { ReactNode } from 'react'
import { Button, clock } from './ui'

type PropRow = {
  name: string
  kind: string
  loadedAt: string
  onReload?: () => void
}

export function PropList({ children }: { children: ReactNode }) {
  return <ul className="divide-y divide-line overflow-hidden rounded-panel border border-line bg-raised">{children}</ul>
}

export function Prop({ name, kind, loadedAt, onReload }: PropRow) {
  return (
    <li className="flex h-14 items-center gap-3 px-3.5">
      <div>
        <p className="font-mono text-mini text-fg">{name}</p>
        <p className="text-micro text-fg-quaternary">{kind}</p>
      </div>
      <p
        key={loadedAt}
        data-testid={`${name}-loaded-at`}
        className="ml-auto animate-arrive font-mono text-mini text-fg-tertiary tabular-nums"
      >
        {clock(loadedAt)}
      </p>
      <div className="w-20 shrink-0 text-right">
        {onReload && (
          <Button aria-label={`Reload ${name}`} onClick={onReload}>
            Reload
          </Button>
        )}
      </div>
    </li>
  )
}
