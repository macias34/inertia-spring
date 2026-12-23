import type { ReactNode } from 'react'
import type { Latest, Note } from '../types'
import { Card, clock } from './ui'

export function NoteRows({ notes }: { notes: Note[] }) {
  return (
    <ul className="divide-y divide-line">
      {notes.map(({ id, title, body }) => (
        <li key={id} className="flex h-9 items-center gap-3 px-3.5 transition-colors hover:bg-white/[0.025]">
          <span className="w-6 shrink-0 font-mono text-micro text-fg-quaternary tabular-nums">{id}</span>
          <span className="shrink-0 font-medium">{title}</span>
          <span className="truncate text-fg-tertiary">{body}</span>
        </li>
      ))}
    </ul>
  )
}

export function NoteList({ notes, loadedAt }: Latest) {
  return (
    <Card title="Latest notes" aside={clock(loadedAt)}>
      <NoteRows notes={notes} />
    </Card>
  )
}

export function NoteCard({ title, note }: { title: string; note: Note }) {
  return (
    <Card title={title}>
      <div className="min-h-28 px-3.5 py-3">
        <h3 className="text-regular font-semibold">{note.title}</h3>
        <p className="mt-1 text-regular text-fg-tertiary">{note.body}</p>
      </div>
    </Card>
  )
}

export function ScrollingList({ loaded, total, children }: { loaded: number; total: number; children: ReactNode }) {
  const everythingIsLoaded = loaded >= total

  return (
    <Card title="All notes" aside={`${loaded} of ${total}`}>
      <div className="h-px bg-line">
        <div className="h-px bg-accent transition-[width] duration-500" style={{ width: `${(loaded / total) * 100}%` }} />
      </div>
      <div data-testid="notes" className="h-72 overflow-y-auto">
        {children}
        {everythingIsLoaded && <p className="px-3.5 py-3 text-mini text-fg-quaternary">That was the last one.</p>}
      </div>
    </Card>
  )
}
