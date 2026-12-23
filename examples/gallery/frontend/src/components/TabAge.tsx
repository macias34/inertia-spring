import { useEffect, useState } from 'react'
import { Button, Card } from './ui'

const asMinutes = (seconds: number) =>
  `${String(Math.floor(seconds / 60)).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')}`

export default function TabAge() {
  const [seconds, setSeconds] = useState(0)

  useEffect(() => {
    const tick = () => setSeconds(Math.floor(performance.now() / 1000))
    tick()
    const timer = setInterval(tick, 250)
    return () => clearInterval(timer)
  }, [])

  return (
    <Card>
      <div className="flex items-center gap-4 px-3.5 py-3">
        <span className="font-mono text-title tabular-nums">{asMinutes(seconds)}</span>
        <p className="text-fg-tertiary">since this tab loaded. Only a full reload starts it over.</p>
        <Button className="ml-auto" onClick={() => window.location.reload()}>
          Full reload
        </Button>
      </div>
    </Card>
  )
}
