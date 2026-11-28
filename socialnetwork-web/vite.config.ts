import { defineConfig } from 'vitest/config'
import react from '@vitejs/plugin-react'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    // Tests import describe/it/expect from 'vitest' explicitly rather than relying on globals.
    globals: false,
    restoreMocks: true,
  },
})
