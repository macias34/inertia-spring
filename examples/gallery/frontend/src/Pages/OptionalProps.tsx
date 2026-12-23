import { router } from '@inertiajs/react'
import { NoteCard } from '../components/notes'
import Question from '../components/Question'
import type { Count, Note } from '../types'

export default function OptionalProps({ count, longest }: { count: Count; longest?: Note }) {
  if (longest) return <NoteCard title="The longest note" note={longest} />

  return (
    <Question title={`${count.total} notes`} button="Find it" onClick={() => router.reload({ only: ['longest'] })}>
      Finding the longest note means reading all of them, so the page came without it.
    </Question>
  )
}
