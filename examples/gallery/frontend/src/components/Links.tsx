import { usePage } from '@inertiajs/react'
import { cloneElement, type ReactElement } from 'react'
import { classes } from './ui'

type LinkElement = ReactElement<{ href: string; className?: string; 'aria-current'?: 'page' }>

export default function Links({ children }: { children: LinkElement[] }) {
  const { url } = usePage()

  return (
    <nav aria-label="Pages" className="flex w-fit rounded-control border border-line bg-raised p-0.5">
      {children.map((link) => {
        const isShown = link.props.href === url
        return cloneElement(link, {
          key: link.props.href,
          'aria-current': isShown ? 'page' : undefined,
          className: classes(
            'focus-ring flex h-6 items-center rounded-small px-3 text-mini font-medium transition-colors',
            isShown ? 'bg-control text-fg' : 'text-fg-tertiary hover:text-fg-secondary',
          ),
        })
      })}
    </nav>
  )
}
