import { Form } from '@inertiajs/react'
import Field from '../components/Field'
import FormCard from '../components/FormCard'
import { Button } from '../components/ui'
import type { Count } from '../types'

export default function NewNote({ count }: { count: Count }) {
  return (
    <FormCard title="New note" notesSaved={count.total}>
      <Form action="/form" method="post" resetOnSuccess>
        {({ errors }) => (
          <>
            <Field name="title" label="Title" placeholder="Leave it empty to see the error" error={errors.title} />
            <Field name="body" label="Text" error={errors.body} />
            <Button type="submit">Save note</Button>
          </>
        )}
      </Form>
    </FormCard>
  )
}
