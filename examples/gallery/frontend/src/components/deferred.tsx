import type { Figures } from '../types'
import { Button, Card, classes } from './ui'

function Skeleton({ className }: { className: string }) {
  return <span aria-hidden="true" className={classes('block animate-breathe rounded-small bg-control', className)} />
}

function Figure({ label, value }: { label: string; value?: string | number }) {
  return (
    <div className="min-w-0">
      <p className="text-mini text-fg-quaternary">{label}</p>
      <p className="mt-0.5 animate-arrive truncate text-title font-semibold">{value}</p>
    </div>
  )
}

export function StatisticsCard({ figures }: { figures?: Figures }) {
  return (
    <Card title="Statistics" aside="deferred">
      <div className="grid h-24 grid-cols-2 items-center px-3.5">
        <Figure label="Words" value={figures?.words} />
        <Figure label="Longest" value={figures?.longestWord} />
      </div>
    </Card>
  )
}

export function Waiting({ title }: { title: string }) {
  return (
    <Card title={title} aside="deferred">
      <div className="flex h-24 flex-col justify-center gap-2.5 px-3.5">
        <Skeleton className="h-3 w-16" />
        <Skeleton className="h-5 w-32" />
      </div>
    </Card>
  )
}

export function Failed({ title, onRetry }: { title: string; onRetry: () => void }) {
  return (
    <Card title={title} aside="deferred, rescued">
      <div className="flex h-24 animate-arrive items-center gap-3 px-3.5">
        <p className="text-fg-tertiary">The {title.toLowerCase()} failed to load.</p>
        <Button className="ml-auto" onClick={onRetry}>
          Try again
        </Button>
      </div>
    </Card>
  )
}
