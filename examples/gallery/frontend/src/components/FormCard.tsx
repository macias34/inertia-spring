import type { ReactNode } from 'react'
import { Card } from './ui'

export default function FormCard({ title, notesSaved, children }: { title: string; notesSaved: number; children: ReactNode }) {
  return (
    <Card title={title} aside={`${notesSaved} notes in the database`}>
      <div className="px-3.5 pt-4 pb-3.5">{children}</div>
    </Card>
  )
}
