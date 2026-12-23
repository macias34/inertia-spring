import { createInertiaApp } from '@inertiajs/react'
import Layout from './components/Layout'
import './styles.css'

createInertiaApp({
  pages: './Pages',
  layout: () => Layout,
  title: (title) => `${title} · inertia-spring`,
  progress: { color: '#5e6ad2' },
})
