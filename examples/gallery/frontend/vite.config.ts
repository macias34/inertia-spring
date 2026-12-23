import inertia from '@inertiajs/vite'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  base: '/build/',
  plugins: [inertia(), react(), tailwindcss()],
  server: {
    port: 5173,
    strictPort: true,
    origin: 'http://localhost:5173',
    // The pages show the Kotlin files of their controllers, which lie outside this folder.
    fs: { allow: ['..'] },
  },
  build: {
    // Gradle adds dist/ as a resources folder, so the app finds static/build/.vite/manifest.json on its classpath.
    outDir: 'dist/static/build',
    manifest: true,
    rolldownOptions: { input: 'src/main.tsx' },
  },
})
