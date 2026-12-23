import FirstAnswer from '../components/FirstAnswer'
import { NoteList } from '../components/notes'
import { Columns } from '../components/ui'
import type { Latest } from '../types'

export default function ServerSideRendering({ latest }: { latest: Latest }) {
  return (
    <>
      <NoteList {...latest} />
      <Columns>
        <FirstAnswer title="Rendered on the server" path="/ssr" />
        <FirstAnswer title="Rendered in the browser" path="/ssr/browser" />
      </Columns>
    </>
  )
}
