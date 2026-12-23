import { createInertiaApp } from '@inertiajs/react'
import createServer from '@inertiajs/react/server'
import type { ComponentType } from 'react'
import { renderToString } from 'react-dom/server'
import Layout from './components/Layout'

const pages = import.meta.glob<{ default: ComponentType }>('./Pages/*.tsx', { eager: true })

createServer((page) =>
  createInertiaApp({
    page,
    resolve: (name) => pages[`./Pages/${name}.tsx`]!,
    layout: () => Layout,
    title: (title) => `${title} · inertia-spring`,
    render: renderToString,
    setup: ({ App, props }) => <App {...props} />,
  }),
)
