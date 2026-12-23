import { Button, Card } from './ui'

export default function TopicList({ title, topics, onReload }: { title: string; topics: string[]; onReload: () => void }) {
  return (
    <Card title={title} aside="once">
      <div className="flex min-h-20 items-center gap-3 px-3.5 py-3">
        <ul className="flex flex-wrap gap-1.5">
          {topics.map((topic) => (
            <li key={topic} className="rounded-full border border-line-strong px-2.5 py-0.5 text-fg-secondary">
              {topic}
            </li>
          ))}
        </ul>
        <Button className="ml-auto" onClick={onReload}>
          Load again
        </Button>
      </div>
    </Card>
  )
}
