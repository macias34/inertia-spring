import { usePage } from '@inertiajs/react'
import { useState } from 'react'
import { Button, Card } from './ui'

type Answer = {
  kind: string
  text: string
}

const HTML_SHOWN = 700

export default function TwoAnswers({ path }: { path: string }) {
  const { version } = usePage()
  const [answer, setAnswer] = useState<Answer | null>(null)

  async function askAsABrowser() {
    const response = await fetch(path)
    const html = await response.text()
    setAnswer({ kind: response.headers.get('Content-Type') ?? '', text: `${html.slice(0, HTML_SHOWN)}…` })
  }

  async function askAsInertia() {
    const headers = { 'X-Inertia': 'true', 'X-Inertia-Version': version ?? '' }
    const response = await fetch(path, { headers })
    setAnswer({
      kind: response.headers.get('Content-Type') ?? '',
      text: JSON.stringify(await response.json(), null, 2),
    })
  }

  return (
    <>
      <div className="pt-2">
        <p className="mb-3 text-fg-tertiary">
          The same address answers HTML on the first visit and only the page&apos;s data after that.
        </p>
        <div className="flex gap-2">
          <Button onClick={askAsABrowser}>First visit</Button>
          <Button onClick={askAsInertia}>Visit from a link</Button>
        </div>
      </div>
      {answer && (
        <Card title="What came back" aside={answer.kind}>
          <pre
            data-testid="answer"
            className="max-h-72 overflow-auto p-3.5 font-mono text-micro leading-4.5 whitespace-pre-wrap text-fg-secondary"
          >
            {answer.text}
          </pre>
        </Card>
      )}
    </>
  )
}
