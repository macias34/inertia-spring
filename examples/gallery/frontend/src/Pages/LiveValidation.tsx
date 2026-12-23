import { Form } from '@inertiajs/react'
import Field from '../components/Field'
import FormCard from '../components/FormCard'
import { Button } from '../components/ui'
import type { Count } from '../types'

export default function LiveValidation({ count }: { count: Count }) {
  return (
    <FormCard title="Invite someone" notesSaved={count.total}>
      <Form action="/live-validation" method="post" validationTimeout={350} resetOnSuccess>
        {({ errors, valid, validate }) => (
          <>
            <Field
              name="name"
              label="Name"
              placeholder="Type two letters and wait"
              error={errors.name}
              isValid={valid('name')}
              onChange={() => validate('name')}
            />
            <Field
              name="email"
              label="Email"
              placeholder="ada@example"
              error={errors.email}
              isValid={valid('email')}
              onChange={() => validate('email')}
            />
            <Button type="submit">Send invitation</Button>
          </>
        )}
      </Form>
    </FormCard>
  )
}
