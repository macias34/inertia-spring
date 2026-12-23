import { usePage } from '@inertiajs/react'
import { useEffect, useState } from 'react'

const SHOWN_FOR_MILLISECONDS = 4000

export default function Toast() {
  const page = usePage()
  const { message } = page.flash
  const [finishedPage, setFinishedPage] = useState<object | null>(null)
  const isFinished = finishedPage === page

  useEffect(() => {
    const timer = setTimeout(() => setFinishedPage(page), SHOWN_FOR_MILLISECONDS)
    return () => clearTimeout(timer)
  }, [page])

  if (!message || isFinished) return null

  return (
    <div
      role="status"
      className="fixed bottom-5 left-1/2 z-50 flex -translate-x-1/2 animate-arrive items-center gap-2.5 rounded-panel border border-line-strong bg-overlay px-3.5 py-2.5 font-medium shadow-[0_8px_32px_rgb(0_0_0/0.5)]"
    >
      <svg viewBox="0 0 16 16" aria-hidden="true" className="size-4 text-success">
        <circle cx="8" cy="8" r="7" fill="currentColor" />
        <path d="m5 8.2 2.1 2.1L11 6.2" fill="none" stroke="#0f1011" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
      {message}
    </div>
  )
}
