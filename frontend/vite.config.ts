/// <reference types="vitest/config" />
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// base condicional (04 §2 D-27): `npm run dev` sirve en `/`; el build de prod debe
// coincidir con el context-path del WAR desplegado (Pampero: /paw-2026a-10/).
export default defineConfig(({ command }) => ({
  base: command === 'serve' ? '/' : '/paw-2026a-10/',
  plugins: [react()],
  build: { outDir: 'dist' },
  server: { proxy: { '/api': 'http://localhost:8080' } },
  test: {
    setupFiles: ['./src/test/setup.ts'],
    environment: 'jsdom',
    globals: false,
  },
}))
