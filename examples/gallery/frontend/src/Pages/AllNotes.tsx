import { InfiniteScroll } from '@inertiajs/react'
import { NoteRows, ScrollingList } from '../components/notes'
import type { Note } from '../types'

export default function AllNotes({ notes }: { notes: { data: Note[]; total: number } }) {
  return (
    <ScrollingList loaded={notes.data.length} total={notes.total}>
      <InfiniteScroll data="notes" onlyNext preserveUrl>
        <NoteRows notes={notes.data} />
      </InfiniteScroll>
    </ScrollingList>
  )
}
