import type { ComponentProps } from 'react'
import { classes } from './ui'

type Props = ComponentProps<'input'> & {
  name: string
  label: string
  error?: string
  isValid?: boolean
}

export default function Field({ name, label, error, isValid = false, placeholder = ' ', ...input }: Props) {
  const isInvalid = error !== undefined

  return (
    <div>
      <label htmlFor={name} className="mb-1.5 block font-medium text-fg-secondary">
        {label}
      </label>
      <div className="relative">
        <input
          id={name}
          name={name}
          placeholder={placeholder}
          autoComplete="off"
          aria-invalid={isInvalid}
          aria-describedby={`${name}-error`}
          className={classes(
            'peer block h-9 w-full rounded-control border bg-panel px-3 text-fg outline-none transition-colors placeholder:text-fg-quaternary focus:border-focus',
            isInvalid ? 'border-danger' : 'border-line-strong',
          )}
          {...input}
        />
        {isValid && (
          <svg
            viewBox="0 0 16 16"
            role="img"
            aria-label={`${label} is fine`}
            className="absolute top-2.5 right-3 size-4 animate-arrive text-success peer-placeholder-shown:hidden"
          >
            <path d="m3.5 8.4 3 3 6-6.6" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
          </svg>
        )}
      </div>
      <p id={`${name}-error`} role={isInvalid ? 'alert' : undefined} className="mt-1 min-h-7 text-mini text-danger">
        {error}
      </p>
    </div>
  )
}
