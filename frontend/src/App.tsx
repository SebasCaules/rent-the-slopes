// Router raíz — S-D.3 (`<AuthProvider>` envolviendo el árbol) + rutas reales de
// la Ola 0 (S-F0.1..S-F0.9) + S-E.4 (catch-all `*` → `RouteNotFound`).
// Las olas siguientes agregan sus rutas acá (integración del orquestador).
import { BrowserRouter, Route, Routes } from 'react-router-dom'
import { AuthProvider } from './auth/AuthContext'
import { ProtectedRoute } from './auth/ProtectedRoute'
import { RouteNotFound } from './routes/error/RouteNotFound'
import { LoginPage } from './routes/auth/LoginPage'
import { RegisterPage } from './routes/auth/RegisterPage'
import { ResetPasswordPage } from './routes/auth/ResetPasswordPage'
import { VerifyEmailSentPage } from './routes/auth/VerifyEmailSentPage'
import { VerifyEmailPage } from './routes/auth/VerifyEmailPage'
import { ReactivateAccountPage } from './routes/auth/ReactivateAccountPage'
import { ProfilePage } from './routes/profile/ProfilePage'
import { PickupSpotOnboardingPage } from './routes/onboarding/PickupSpotOnboardingPage'
import { AdminUsersPage } from './routes/admin/AdminUsersPage'

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          {/* públicas (auth) */}
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/verify-email/sent" element={<VerifyEmailSentPage />} />
          <Route path="/verify-email" element={<VerifyEmailPage />} />
          <Route path="/account/reactivate" element={<ReactivateAccountPage />} />

          {/* protegidas (UX-only; la authz real es el backend — 04 §1.6) */}
          <Route element={<ProtectedRoute />}>
            <Route path="/profile" element={<ProfilePage />} />
            <Route path="/onboarding/pickup-spot" element={<PickupSpotOnboardingPage />} />
          </Route>
          <Route element={<ProtectedRoute role="ADMIN" />}>
            <Route path="/admin/users" element={<AdminUsersPage />} />
          </Route>

          <Route path="*" element={<RouteNotFound />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}

export default App
