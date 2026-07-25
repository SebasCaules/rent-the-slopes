import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { QueryClientProvider } from '@tanstack/react-query'
// Design system completo (bootstrap + tokens + componentes) — colors.css va primero adentro (03 §1)
import './styles/index.css'
// Registra la implementación real de refreshTokens() en `auth/refresh` como
// side effect del import (S-D.2) — tiene que ejecutarse antes de que cualquier
// request pase por el interceptor de `api/client.ts`.
import './auth/authApi'
import App from './App.tsx'
import { queryClient } from './api/queryClient.ts'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <App />
    </QueryClientProvider>
  </StrictMode>,
)
