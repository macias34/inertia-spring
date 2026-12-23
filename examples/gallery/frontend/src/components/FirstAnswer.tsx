import { useEffect, useState } from 'react'
import { Card } from './ui'

const MARKUP_SHOWN = 290

type Content = {
  length: number
  start: string
}

async function contentOf(path: string): Promise<Content> {
  const html = await (await fetch(path)).text()
  const app = new DOMParser().parseFromString(html, 'text/html').getElementById('app')
  const length = app?.innerHTML.length ?? 0

  app?.querySelectorAll('[class], [data-testid]').forEach((element) => {
    element.removeAttribute('class')
    element.removeAttribute('data-testid')
  })
  return { length, start: app?.querySelector('main')?.innerHTML.slice(0, MARKUP_SHOWN) ?? '' }
}

export default function FirstAnswer({ title, path }: { title: string; path: string }) {
  const [content, setContent] = useState<Content | null>(null)
  const isEmpty = content?.length === 0

  useEffect(() => {
    contentOf(path).then(setContent)
  }, [path])

  return (
    <Card title={title} aside={content === null ? '' : `${content.length.toLocaleString('en')} characters`}>
      <div data-testid={title} className="h-56 overflow-hidden p-3.5 font-mono text-micro leading-4.5 wrap-anywhere">
        <span className="text-fg-quaternary">{'<div id="app">'}</span>
        {isEmpty ? (
          <p className="my-1 font-sans text-small text-fg-tertiary">Empty until the JavaScript has loaded and run.</p>
        ) : (
          <p className="text-fg-secondary">{content && `… ${content.start} …`}</p>
        )}
        <span className="text-fg-quaternary">{'</div>'}</span>
      </div>
    </Card>
  )
}
