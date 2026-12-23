import { Link } from '@inertiajs/react'
import { exhibits, rooms } from '../gallery'

export default function Home() {
  return (
    <>
      <header className="mb-10">
        <h1 className="text-title font-semibold">Inertia for Spring</h1>
        <p className="mt-2 text-regular text-fg-tertiary text-pretty">
          React pages straight from Spring controllers. Each of these {exhibits.length} pages shows one feature, the
          Kotlin and React code behind it, and what the server had to load.
        </p>
      </header>
      {rooms.map((room) => (
        <section key={room.name} className="mb-8">
          <h2 className="mb-2 text-mini font-medium text-fg-quaternary">{room.name}</h2>
          <ul className="divide-y divide-line overflow-hidden rounded-panel border border-line bg-raised">
            {room.exhibits.map((exhibit) => (
              <li key={exhibit.path}>
                <Link
                  href={exhibit.path}
                  className="focus-ring flex items-baseline gap-4 px-4 py-3 transition-colors hover:bg-white/[0.03]"
                >
                  <span className="w-44 shrink-0 font-medium">{exhibit.name}</span>
                  <span className="text-fg-tertiary">{exhibit.title}</span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      ))}
    </>
  )
}
