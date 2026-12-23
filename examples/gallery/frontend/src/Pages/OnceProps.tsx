import { Link, router } from '@inertiajs/react'
import Links from '../components/Links'
import TopicList from '../components/TopicList'

export default function OnceProps({ step, topics }: { step: number; topics: string[] }) {
  return (
    <>
      <Links>
        <Link href="/once/1">Page 1</Link>
        <Link href="/once/2">Page 2</Link>
        <Link href="/once/3">Page 3</Link>
      </Links>
      <TopicList title={`Topics on page ${step}`} topics={topics} onReload={() => router.reload({ only: ['topics'] })} />
    </>
  )
}
