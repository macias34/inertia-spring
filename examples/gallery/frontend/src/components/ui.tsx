import type { ComponentProps, ReactNode } from 'react'

export const classes = (...names: (string | false | undefined)[]) => names.filter(Boolean).join(' ')

export const clock = (time: string) => time.slice(0, 12)

const buttonLooks = {
  primary: 'bg-accent text-white hover:bg-accent-hover',
  secondary: 'border border-line-strong bg-raised text-fg-secondary hover:bg-control hover:text-fg',
}

export function Button({
  type = 'button',
  look = type === 'submit' ? 'primary' : 'secondary',
  className,
  ...props
}: ComponentProps<'button'> & { look?: keyof typeof buttonLooks }) {
  return (
    <button
      type={type}
      className={classes(
        'focus-ring inline-flex h-7 shrink-0 items-center justify-center rounded-control px-2.5 text-mini font-medium transition-colors',
        buttonLooks[look],
        className,
      )}
      {...props}
    />
  )
}

export function Card({
  title,
  aside,
  children,
  className,
}: {
  title?: ReactNode
  aside?: ReactNode
  children: ReactNode
  className?: string
}) {
  return (
    <section className={classes('overflow-hidden rounded-panel border border-line bg-raised', className)}>
      {title && (
        <header className="flex h-9 items-center justify-between gap-3 border-b border-line px-3.5">
          <h2 className="shrink-0 font-medium text-fg-secondary">{title}</h2>
          {aside && <span className="truncate font-mono text-micro text-fg-quaternary tabular-nums">{aside}</span>}
        </header>
      )}
      {children}
    </section>
  )
}

export function Columns({ children }: { children: ReactNode }) {
  return <div className="grid gap-4 @lg:grid-cols-2">{children}</div>
}
