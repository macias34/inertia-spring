import { Link } from '@inertiajs/react'
import CurrentUser from '../components/CurrentUser'
import Links from '../components/Links'
import { NoteCard } from '../components/notes'
import TabAge from '../components/TabAge'
import type { Note } from '../types'

export default function Navigation({ note }: { note: Note }) {
  return (
    <>
      <Links>
        <Link href="/navigation/1">Note 1</Link>
        <Link href="/navigation/2">Note 2</Link>
        <Link href="/navigation/3">Note 3</Link>
      </Links>
      <NoteCard title={`Note ${note.id}`} note={note} />
      <CurrentUser />
      <TabAge />
    </>
  )
}
