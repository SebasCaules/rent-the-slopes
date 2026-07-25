import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
// colors.css primero: la cascada de tokens del design system gana sobre cualquier CSS de componente (03 §1)
import './styles/colors.css'
import './index.css'
import App from './App.tsx'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
