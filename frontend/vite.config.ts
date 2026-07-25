/// <reference types="vitest/config" />
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// S-08 (runbook `05-execution-runbook.md`, code-splitting): `App.tsx` importa
// cada pantalla con `React.lazy`. Sin agrupar, cada import dinámico termina en
// su propio chunk (~36 archivos); acá los juntamos en 5 chunks nombrados por
// vertical para que el navegador baje un solo archivo por área de la app en
// vez de docenas de fragmentos chiquitos. `manualChunks` sigue soportado en
// rolldown (motor de Vite 8) aunque está deprecado a favor de
// `output.codeSplitting.groups` — se mantiene acá por ser la API estable y
// portable a un Vite/Rollup clásico si se necesitara en el futuro.
function routeChunk(id: string): string | undefined {
  if (!id.includes('/src/routes/')) {
    return undefined
  }
  if (id.includes('/src/routes/auth/')) {
    return 'route-auth'
  }
  if (
    id.includes('/src/routes/landing/') ||
    id.includes('/src/routes/catalog/') ||
    id.includes('/src/routes/products/ProductDetailPage') ||
    id.includes('/src/routes/products/ProductAvailabilityPage')
  ) {
    return 'route-catalog'
  }
  if (
    id.includes('/src/routes/publish/') ||
    id.includes('/src/routes/my-listings/MyListingsPage') ||
    id.includes('/src/routes/products/EditProductPage') ||
    id.includes('/src/routes/products/ReplicateProductPage') ||
    id.includes('/src/routes/products/ProductStatisticsPage') ||
    id.includes('/src/routes/products/ProductPausesPage') ||
    id.includes('/src/routes/locations/') ||
    id.includes('/src/routes/onboarding/') ||
    id.includes('/src/routes/profile/')
  ) {
    return 'route-provider'
  }
  if (
    id.includes('/src/routes/dashboard/') ||
    id.includes('/src/routes/rents/') ||
    id.includes('/src/routes/favorites/') ||
    id.includes('/src/routes/history/') ||
    id.includes('/src/routes/my-listings/MyReportsPage') ||
    id.includes('/src/routes/my-listings/MyProductReportsPage') ||
    id.includes('/src/routes/my-listings/ReportRespondPage')
  ) {
    return 'route-dashboard'
  }
  if (id.includes('/src/routes/admin/')) {
    return 'route-admin'
  }
  return undefined
}

// base condicional (04 §2 D-27): `npm run dev` sirve en `/`; el build de prod debe
// coincidir con el context-path del WAR desplegado (Pampero: /paw-2026a-10/).
export default defineConfig(({ command }) => ({
  base: command === 'serve' ? '/' : '/paw-2026a-10/',
  plugins: [react()],
  build: {
    outDir: 'dist',
    rolldownOptions: {
      output: {
        manualChunks: routeChunk,
      },
    },
  },
  server: { proxy: { '/api': 'http://localhost:8080' } },
  test: {
    setupFiles: ['./src/test/setup.ts'],
    environment: 'jsdom',
    globals: false,
  },
}))
