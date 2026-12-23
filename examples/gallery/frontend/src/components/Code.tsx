import { useEffect, useRef, useState } from 'react'
import { linesOf, tokensOf, type Token } from '../code'
import type { Exhibit, SourceFile } from '../gallery'
import { classes } from './ui'

const colours: Record<Token['kind'], string> = {
  plain: 'text-fg-tertiary',
  keyword: 'text-[#a5adf0]',
  string: 'text-[#8fd6b0]',
  annotation: 'text-[#e0b874]',
  number: 'text-[#e0b874]',
  type: 'text-fg-secondary',
  call: 'text-fg',
}

const WRAPPED_LINE_INDENT = 8
const LINES_KEPT_ABOVE = 3
const LINE_HEIGHT = 19

function FileTab({ file, isOpen, onOpen }: { file: SourceFile; isOpen: boolean; onOpen: () => void }) {
  const nameStart = file.path.lastIndexOf('/') + 1

  return (
    <button
      type="button"
      role="tab"
      aria-selected={isOpen}
      onClick={onOpen}
      className={classes(
        'focus-ring flex min-h-7 w-full items-center gap-3 rounded-control px-2 py-1 text-left transition-colors',
        isOpen ? 'bg-white/8' : 'hover:bg-white/4',
      )}
    >
      <span className={classes('w-19 shrink-0 text-mini font-medium', isOpen ? 'text-fg' : 'text-fg-tertiary')}>
        {file.role}
      </span>
      <span className="font-mono text-micro wrap-anywhere text-fg-quaternary">
        {file.path.slice(0, nameStart)}
        <wbr />
        <span className={isOpen ? 'text-fg' : 'text-fg-secondary'}>{file.path.slice(nameStart)}</span>
      </span>
    </button>
  )
}

function Source({ file, component, onOpenPage }: { file: SourceFile; component: string; onOpenPage: () => void }) {
  const scroller = useRef<HTMLPreElement>(null)
  const nameOfThePage = `"${component}"`

  useEffect(() => {
    const code = scroller.current
    const feature = code?.querySelector<HTMLElement>('[data-feature]')
    if (!code || !feature) return

    const isOutOfSight = feature.offsetTop > code.clientHeight
    code.scrollTop = isOutOfSight ? feature.offsetTop - LINES_KEPT_ABOVE * LINE_HEIGHT : 0
  }, [file])

  return (
    <pre
      ref={scroller}
      role="tabpanel"
      aria-label={file.role}
      className="relative min-h-0 flex-1 overflow-y-auto py-3 font-mono text-[11.5px] leading-[19px]"
    >
      <code>
        {linesOf(file.path).map((line, index) => {
          const isTheFeature = file.highlights.test(line)
          const indentation = line.length - line.trimStart().length
          return (
            <span
              key={index}
              data-feature={isTheFeature || undefined}
              className={classes(
                'block border-l-2 pr-4 whitespace-pre-wrap',
                isTheFeature ? 'border-accent bg-accent/12' : 'border-transparent',
              )}
              style={{ paddingLeft: `calc(14px + ${indentation + WRAPPED_LINE_INDENT}ch)`, textIndent: `-${WRAPPED_LINE_INDENT}ch` }}
            >
              {tokensOf(line.trimStart(), file.path).map((token, position) =>
                token.text === nameOfThePage ? (
                  <button
                    key={position}
                    type="button"
                    title="Open the React page"
                    onClick={onOpenPage}
                    className={classes('focus-ring underline decoration-dotted underline-offset-3 hover:decoration-solid', colours.string)}
                  >
                    {token.text}
                  </button>
                ) : (
                  <span key={position} className={colours[token.kind]}>
                    {token.text}
                  </span>
                ),
              )}
              {line === '' && ' '}
            </span>
          )
        })}
      </code>
    </pre>
  )
}

export default function Code({ exhibit }: { exhibit: Exhibit }) {
  const { component, controller, page, alsoRead } = exhibit
  const files = [controller, page, ...(alsoRead ? [alsoRead] : [])]
  const [open, setOpen] = useState(controller)

  return (
    <section aria-label="Code" className="flex min-h-0 flex-1 flex-col">
      <header className="flex h-11 shrink-0 items-center justify-between px-4">
        <h2 className="font-medium">Code</h2>
        <span className="font-mono text-micro text-fg-quaternary">examples/gallery/</span>
      </header>
      <div role="tablist" aria-label="Files" className="shrink-0 space-y-px border-b border-line px-2 pb-2">
        {files.map((file) => (
          <FileTab key={file.path} file={file} isOpen={file === open} onOpen={() => setOpen(file)} />
        ))}
      </div>
      <Source file={open} component={component} onOpenPage={() => setOpen(page)} />
    </section>
  )
}
