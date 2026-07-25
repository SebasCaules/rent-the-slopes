// Router raíz — S-D.3 (`<AuthProvider>` envolviendo el árbol) + S-D.4
// (`/login`, `/register`) + S-E.4 (catch-all `*` → `RouteNotFound`).
//
// `/protected-probe` es una ruta de prueba SOLO para el done-test manual de
// S-D.4 (verificar que `<ProtectedRoute>` redirige/renderiza correctamente
// contra un backend real) — la Pieza 4 la reemplaza por rutas reales.
import { BrowserRouter, Route, Routes } from 'react-router-dom'
import { AuthProvider } from './auth/AuthContext'
import { ProtectedRoute } from './auth/ProtectedRoute'
import { LoginPage } from './routes/LoginPage'
import { RegisterPage } from './routes/RegisterPage'
import { RouteNotFound } from './routes/error/RouteNotFound'

function ProtectedProbe() {
  return <div data-testid="protected-probe">protected</div>
}

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route element={<ProtectedRoute />}>
            <Route path="/protected-probe" element={<ProtectedProbe />} />
          </Route>
          <Route path="*" element={<RouteNotFound />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}

export default App
