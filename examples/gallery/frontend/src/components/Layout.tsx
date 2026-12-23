import { Head, Link, router, usePage } from '@inertiajs/react'
import { useEffect, useState, type ReactNode } from 'react'
import { exhibits, exhibitShownBy, roomOf, rooms, type Exhibit } from '../gallery'
import { watchTheServer } from '../serverLog'
import Code from './Code'
import ServerLog from './ServerLog'
import Toast from './Toast'
import { classes } from './ui'

function Kbd({ children }: { children: ReactNode }) {
  return (
    <kbd className="inline-flex h-4.5 min-w-4.5 items-center justify-center rounded-small border border-line-strong bg-raised px-1 font-sans text-micro text-fg-tertiary">
      {children}
    </kbd>
  )
}

function Mark() {
  return (
    <svg viewBox="0 0 16 16" aria-hidden="true" className="size-4">
      <rect x="1" y="1" width="6" height="14" rx="1.5" fill="var(--color-accent)" />
      <rect x="9" y="1" width="6" height="6" rx="1.5" fill="var(--color-fg-tertiary)" />
      <rect x="9" y="9" width="6" height="6" rx="1.5" fill="var(--color-line-strong)" />
    </svg>
  )
}

function useKeys(actions: Record<string, () => void>) {
  useEffect(() => {
    function act(event: KeyboardEvent) {
      const target = event.target as HTMLElement
      const isTyping = target.closest('input, textarea') !== null
      const usesAModifier = event.metaKey || event.ctrlKey || event.altKey
      if (!isTyping && !usesAModifier) actions[event.key]?.()
    }

    window.addEventListener('keydown', act)
    return () => window.removeEventListener('keydown', act)
  }, [actions])
}

function SidebarButton({ isOpen, onClick }: { isOpen: boolean; onClick: () => void }) {
  const name = isOpen ? 'Hide sidebar' : 'Show sidebar'

  return (
    <button
      type="button"
      aria-label={name}
      title={`${name} [`}
      onClick={onClick}
      className="focus-ring -ml-2 hidden size-7 items-center justify-center rounded-control text-fg-tertiary transition-colors hover:bg-white/5 hover:text-fg lg:flex"
    >
      <svg viewBox="0 0 16 16" aria-hidden="true" className="size-4">
        <rect x="1.75" y="2.75" width="12.5" height="10.5" rx="2" fill="none" stroke="currentColor" strokeWidth="1.5" />
        <rect x="4" y="5" width="2" height="6" rx="0.75" fill="currentColor" />
      </svg>
    </button>
  )
}

type Stop = Pick<Exhibit, 'name' | 'path'>

const home: Stop = { name: 'Gallery', path: '/' }

const stepLook =
  'focus-ring flex h-7 min-w-7 items-center justify-center gap-1.5 rounded-control px-1.5 text-fg-tertiary transition-colors hover:bg-white/5 hover:text-fg'

function Arrow({ path }: { path: string }) {
  return (
    <svg viewBox="0 0 16 16" aria-hidden="true" className="size-4">
      <path d={path} fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}

function Steps({ position, previous, next }: { position: number; previous?: Stop; next?: Stop }) {
  return (
    <nav aria-label="Previous and next" className="-mr-2 ml-auto flex shrink-0 items-center gap-1">
      {previous && (
        <Link href={previous.path} aria-label={`Previous: ${previous.name}`} title={`${previous.name} ←`} className={stepLook}>
          <Arrow path="M13 8H3m4-4L3 8l4 4" />
        </Link>
      )}
      {position > 0 && (
        <span className="px-1 text-mini whitespace-nowrap text-fg-quaternary tabular-nums">
          {position} / {exhibits.length}
        </span>
      )}
      {next && (
        <Link href={next.path} aria-label={`Next: ${next.name}`} title={`${next.name} →`} className={stepLook}>
          <span className="hidden font-medium md:inline">{next.name}</span>
          <Arrow path="M3 8h10M9 4l4 4-4 4" />
        </Link>
      )}
    </nav>
  )
}

function Sidebar({ shown, isOpen }: { shown?: Exhibit; isOpen: boolean }) {
  return (
    <aside className={classes('flex shrink-0 flex-col lg:w-58', !isOpen && 'lg:hidden')}>
      <Link href="/" className="focus-ring flex h-11 items-center gap-2 rounded-control px-3 font-semibold">
        <Mark />
        inertia-spring
      </Link>
      <nav aria-label="Gallery" className="flex gap-4 overflow-x-auto px-1 pb-2 lg:mt-2 lg:block lg:space-y-5 lg:overflow-visible">
        {rooms.map((room) => (
          <div key={room.name} className="shrink-0">
            <h2 className="px-2 pb-1 text-mini text-fg-quaternary">{room.name}</h2>
            <ul className="flex gap-px lg:block lg:space-y-px">
              {room.exhibits.map((exhibit) => {
                const isShown = exhibit === shown
                return (
                  <li key={exhibit.path}>
                    <Link
                      href={exhibit.path}
                      aria-current={isShown ? 'page' : undefined}
                      className={classes(
                        'focus-ring flex h-7 items-center rounded-control px-2 font-medium whitespace-nowrap transition-colors',
                        isShown ? 'bg-white/8 text-fg' : 'text-fg-tertiary hover:bg-white/4 hover:text-fg-secondary',
                      )}
                    >
                      {exhibit.name}
                    </Link>
                  </li>
                )
              })}
            </ul>
          </div>
        ))}
      </nav>
      <div className="mt-auto hidden space-y-1.5 px-3 py-3 text-mini text-fg-quaternary lg:block">
        <p className="flex items-center gap-1.5">
          <Kbd>J</Kbd>
          <Kbd>K</Kbd>
          <Kbd>→</Kbd>
          <Kbd>←</Kbd>
          next, previous
        </p>
        <p className="flex items-center gap-1.5">
          <Kbd>[</Kbd>
          hide the sidebar
        </p>
      </div>
    </aside>
  )
}

export default function Layout({ children }: { children: ReactNode }) {
  const { component } = usePage()
  const shown = exhibitShownBy(component)
  const stops = [home, ...exhibits]
  const position = shown ? stops.indexOf(shown) : 0
  const previous = stops[position - 1]
  const next = stops[position + 1]
  const [sidebarIsOpen, setSidebarIsOpen] = useState(true)
  const toggleTheSidebar = () => setSidebarIsOpen(!sidebarIsOpen)
  const goTo = (stop?: Stop) => stop && router.visit(stop.path)

  useEffect(watchTheServer, [])
  useKeys({
    j: () => goTo(next),
    k: () => goTo(previous),
    ArrowRight: () => goTo(next),
    ArrowLeft: () => goTo(previous),
    '[': toggleTheSidebar,
  })

  return (
    <div className="flex min-h-screen flex-col gap-1 bg-canvas p-2 lg:h-screen lg:flex-row lg:overflow-hidden">
      <Head title={shown?.title ?? 'Gallery'} />
      <Sidebar shown={shown} isOpen={sidebarIsOpen} />
      <div className="flex min-w-0 flex-1 flex-col overflow-hidden rounded-panel border border-line bg-panel">
        <header className="flex h-11 shrink-0 items-center gap-2 border-b border-line px-5">
          <SidebarButton isOpen={sidebarIsOpen} onClick={toggleTheSidebar} />
          <span className="text-fg-tertiary">{shown ? roomOf(shown)?.name : 'Gallery'}</span>
          {shown && (
            <>
              <span className="text-fg-quaternary">›</span>
              <span className="truncate font-medium">{shown.name}</span>
            </>
          )}
          <Steps position={position} previous={previous} next={next} />
        </header>
        <div className="flex min-h-0 flex-1 flex-col lg:flex-row">
          <main className="min-w-0 flex-1 px-6 py-8 lg:overflow-y-auto lg:px-10">
            <div className="@container mx-auto max-w-160">
              {shown && (
                <header className="mb-7">
                  <h1 className="text-title font-semibold text-balance">{shown.title}</h1>
                  <p className="mt-2 text-regular text-fg-tertiary text-pretty">{shown.about}</p>
                </header>
              )}
              <div className="space-y-4">{children}</div>
            </div>
          </main>
          {shown && (
            <div
              className={classes(
                'grid shrink-0 grid-cols-[minmax(0,1fr)] divide-y divide-line border-t border-line lg:grid-rows-2 lg:border-t-0 lg:border-l',
                sidebarIsOpen ? 'lg:w-100 xl:w-115 2xl:w-150' : 'lg:w-159 xl:w-174 2xl:w-209',
              )}
            >
              <Code key={shown.component} exhibit={shown} />
              <ServerLog />
            </div>
          )}
        </div>
      </div>
      <Toast />
    </div>
  )
}
