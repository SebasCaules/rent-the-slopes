import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { QueryClientProvider } from '@tanstack/react-query'
// Design system completo (bootstrap + tokens + componentes) — colors.css va primero adentro (03 §1)
import './styles/index.css'
// Inicializa react-i18next (S-G.2 adelantado) — debe ejecutarse antes de que
// cualquier componente llame `useTranslation()`.
import './i18n'
// Registra la implementación real de refreshTokens() en `auth/refresh` como
// side effect del import (S-D.2) — tiene que ejecutarse antes de que cualquier
// request pase por el interceptor de `api/client.ts`.
import './auth/authApi'
import App from './App.tsx'
import { queryClient } from './api/queryClient.ts'

/**
 * Modo demo sin backend (mock-first, 06 §4): SOLO en dev y SOLO si
 * `localStorage['rts-mock'] === '1'`, levanta el service worker de MSW con los
 * mismos handlers/fixtures de los tests. El import es dinámico: ni MSW ni las
 * fixtures entran al bundle de producción.
 */
async function enableMocking(): Promise<void> {
  if (!import.meta.env.DEV || localStorage.getItem('rts-mock') !== '1') {
    return
  }
  const { worker } = await import('./test/msw/browser')
  await worker.start({
    onUnhandledRequest: 'bypass',
    serviceWorker: { url: '/mockServiceWorker.js' },
  })
}

void enableMocking().then(() => {
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <QueryClientProvider client={queryClient}>
        <App />
      </QueryClientProvider>
    </StrictMode>,
  )
})
