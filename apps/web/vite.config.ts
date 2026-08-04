import path from 'node:path'
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // Spotify's OAuth redirect URI requires the literal loopback IP, not the
    // "localhost" hostname — bind explicitly so that address actually works.
    host: '127.0.0.1',
  },
  resolve: {
    alias: {
      '@langcast/core': path.resolve(__dirname, '../../packages/core/src/index.ts'),
    },
  },
})
