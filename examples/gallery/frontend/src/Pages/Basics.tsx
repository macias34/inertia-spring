import { NoteList } from '../components/notes'
import TwoAnswers from '../components/TwoAnswers'
import type { Latest } from '../types'

export default function Basics({ latest }: { latest: Latest }) {
  return (
    <>
      <NoteList {...latest} />
      <TwoAnswers path="/basics" />
    </>
  )
}
