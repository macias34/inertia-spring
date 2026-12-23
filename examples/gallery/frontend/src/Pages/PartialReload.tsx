import { router } from '@inertiajs/react'
import { Prop, PropList } from '../components/PropList'
import { Button } from '../components/ui'
import type { Count, Latest } from '../types'

type Props = {
  latest: Latest
  count: Count
  serverTime: string
}

export default function PartialReload({ latest, count, serverTime }: Props) {
  return (
    <>
      <PropList>
        <Prop name="latest" kind="lazy" loadedAt={latest.loadedAt} onReload={() => router.reload({ only: ['latest'] })} />
        <Prop name="count" kind="lazy" loadedAt={count.countedAt} onReload={() => router.reload({ only: ['count'] })} />
        <Prop name="serverTime" kind="always" loadedAt={serverTime} />
      </PropList>
      <Button onClick={() => router.reload()}>Reload everything</Button>
    </>
  )
}
