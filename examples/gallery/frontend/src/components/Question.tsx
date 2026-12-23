import type { ReactNode } from 'react'
import { Button, Card } from './ui'

type Props = {
  title: string
  button: string
  onClick: () => void
  children: ReactNode
}

export default function Question({ title, button, onClick, children }: Props) {
  return (
    <Card title={title}>
      <div className="flex min-h-28 items-center gap-4 px-3.5 py-3">
        <p className="text-fg-tertiary">{children}</p>
        <Button look="primary" className="ml-auto" onClick={onClick}>
          {button}
        </Button>
      </div>
    </Card>
  )
}
