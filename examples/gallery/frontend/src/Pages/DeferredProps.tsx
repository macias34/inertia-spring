import { Deferred, router } from '@inertiajs/react'
import { Failed, StatisticsCard, Waiting } from '../components/deferred'
import { NoteList } from '../components/notes'
import { Card, Columns } from '../components/ui'
import type { Figures, Latest } from '../types'

export default function DeferredProps({ latest, statistics }: { latest: Latest; statistics?: Figures }) {
  return (
    <>
      <NoteList {...latest} />
      <Columns>
        <Deferred data="statistics" fallback={<Waiting title="Statistics" />}>
          <StatisticsCard figures={statistics} />
        </Deferred>
        <Deferred
          data="forecast"
          fallback={<Waiting title="Forecast" />}
          rescue={<Failed title="Forecast" onRetry={() => router.reload({ only: ['forecast'] })} />}
        >
          <Card title="Forecast">Sunny</Card>
        </Deferred>
      </Columns>
    </>
  )
}
