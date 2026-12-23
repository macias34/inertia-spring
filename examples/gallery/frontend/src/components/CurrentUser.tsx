import { usePage } from '@inertiajs/react'
import { Card } from './ui'

export default function CurrentUser() {
  const { user } = usePage().props

  return (
    <Card title="Signed in as" aside="shared prop">
      <p className="px-3.5 py-3">{user.name}</p>
    </Card>
  )
}
