// Router raíz — AuthProvider + Layout compartido (Navbar/Footer/ToastProvider,
// FX-16) para las pantallas de la app; las de auth usan su AuthNavbar propio.
// Rutas integradas por el orquestador al cierre de cada ola (Olas 0 y 1).
//
// S-08 (runbook `05-execution-runbook.md`, code-splitting): cada pantalla se
// importa con `React.lazy` en vez de estático. Los named exports no calzan
// directo con `React.lazy` (que espera `{ default }`), de ahí el
// `.then(m => ({ default: m.X }))` en cada import. `vite.config.ts` agrupa
// estos imports dinámicos en 5 chunks nombrados por vertical
// (`output.manualChunks`) — auth / catálogo-detalle / provider /
// dashboards-rents / admin — en vez de un chunk separado por pantalla.
import { lazy, Suspense } from 'react'
import { BrowserRouter, Route, Routes } from 'react-router-dom'
import { AuthProvider } from './auth/AuthContext'
import { ProtectedRoute } from './auth/ProtectedRoute'
import { RouteNotFound } from './routes/error/RouteNotFound'
import { RouteFallback } from './routes/RouteFallback'
import { Layout } from './routes/Layout'

// --- auth (chunk `route-auth`) ---
const LoginPage = lazy(() => import('./routes/auth/LoginPage').then((m) => ({ default: m.LoginPage })))
const RegisterPage = lazy(() =>
  import('./routes/auth/RegisterPage').then((m) => ({ default: m.RegisterPage })),
)
const ResetPasswordPage = lazy(() =>
  import('./routes/auth/ResetPasswordPage').then((m) => ({ default: m.ResetPasswordPage })),
)
const VerifyEmailSentPage = lazy(() =>
  import('./routes/auth/VerifyEmailSentPage').then((m) => ({ default: m.VerifyEmailSentPage })),
)
const VerifyEmailPage = lazy(() =>
  import('./routes/auth/VerifyEmailPage').then((m) => ({ default: m.VerifyEmailPage })),
)
const ReactivateAccountPage = lazy(() =>
  import('./routes/auth/ReactivateAccountPage').then((m) => ({ default: m.ReactivateAccountPage })),
)

// --- catálogo / detalle (chunk `route-catalog`) ---
const LandingPage = lazy(() => import('./routes/landing/LandingPage').then((m) => ({ default: m.LandingPage })))
const CatalogPage = lazy(() => import('./routes/catalog/CatalogPage').then((m) => ({ default: m.CatalogPage })))
const ProductDetailPage = lazy(() =>
  import('./routes/products/ProductDetailPage').then((m) => ({ default: m.ProductDetailPage })),
)
const ProductAvailabilityPage = lazy(() =>
  import('./routes/products/ProductAvailabilityPage').then((m) => ({ default: m.ProductAvailabilityPage })),
)

// --- provider (gestión de publicaciones, chunk `route-provider`) ---
const MyListingsPage = lazy(() =>
  import('./routes/my-listings/MyListingsPage').then((m) => ({ default: m.MyListingsPage })),
)
const PublishPage = lazy(() => import('./routes/publish/PublishPage').then((m) => ({ default: m.PublishPage })))
const EditProductPage = lazy(() =>
  import('./routes/products/EditProductPage').then((m) => ({ default: m.EditProductPage })),
)
const ReplicateProductPage = lazy(() =>
  import('./routes/products/ReplicateProductPage').then((m) => ({ default: m.ReplicateProductPage })),
)
const ProductStatisticsPage = lazy(() =>
  import('./routes/products/ProductStatisticsPage').then((m) => ({ default: m.ProductStatisticsPage })),
)
const ProductPausesPage = lazy(() =>
  import('./routes/products/ProductPausesPage').then((m) => ({ default: m.ProductPausesPage })),
)
const RequestLocationPage = lazy(() =>
  import('./routes/locations/RequestLocationPage').then((m) => ({ default: m.RequestLocationPage })),
)
const ProfilePage = lazy(() => import('./routes/profile/ProfilePage').then((m) => ({ default: m.ProfilePage })))
const PickupSpotOnboardingPage = lazy(() =>
  import('./routes/onboarding/PickupSpotOnboardingPage').then((m) => ({
    default: m.PickupSpotOnboardingPage,
  })),
)

// --- dashboards / rents (chunk `route-dashboard`) ---
const FavoritesPage = lazy(() =>
  import('./routes/favorites/FavoritesPage').then((m) => ({ default: m.FavoritesPage })),
)
const HistoryPage = lazy(() => import('./routes/history/HistoryPage').then((m) => ({ default: m.HistoryPage })))
const RentsDashboardPage = lazy(() =>
  import('./routes/dashboard/RentsDashboardPage').then((m) => ({ default: m.RentsDashboardPage })),
)
const ReceivedDashboardPage = lazy(() =>
  import('./routes/dashboard/ReceivedDashboardPage').then((m) => ({ default: m.ReceivedDashboardPage })),
)
const RentManagePage = lazy(() =>
  import('./routes/rents/RentManagePage').then((m) => ({ default: m.RentManagePage })),
)
const RentReviewPage = lazy(() =>
  import('./routes/rents/RentReviewPage').then((m) => ({ default: m.RentReviewPage })),
)
const MyReportsPage = lazy(() =>
  import('./routes/my-listings/MyReportsPage').then((m) => ({ default: m.MyReportsPage })),
)
const MyProductReportsPage = lazy(() =>
  import('./routes/my-listings/MyProductReportsPage').then((m) => ({ default: m.MyProductReportsPage })),
)
const ReportRespondPage = lazy(() =>
  import('./routes/my-listings/ReportRespondPage').then((m) => ({ default: m.ReportRespondPage })),
)

// --- admin (chunk `route-admin`) ---
const AdminUsersPage = lazy(() =>
  import('./routes/admin/AdminUsersPage').then((m) => ({ default: m.AdminUsersPage })),
)
const AdminProductsPage = lazy(() =>
  import('./routes/admin/AdminProductsPage').then((m) => ({ default: m.AdminProductsPage })),
)
const AdminReportsPage = lazy(() =>
  import('./routes/admin/AdminReportsPage').then((m) => ({ default: m.AdminReportsPage })),
)
const AdminReportsRepeatedPage = lazy(() =>
  import('./routes/admin/AdminReportsRepeatedPage').then((m) => ({ default: m.AdminReportsRepeatedPage })),
)
const AdminReportsByProductPage = lazy(() =>
  import('./routes/admin/AdminReportsByProductPage').then((m) => ({ default: m.AdminReportsByProductPage })),
)
const AdminReportDetailPage = lazy(() =>
  import('./routes/admin/AdminReportDetailPage').then((m) => ({ default: m.AdminReportDetailPage })),
)
const AdminLocationsPage = lazy(() =>
  import('./routes/admin/AdminLocationsPage').then((m) => ({ default: m.AdminLocationsPage })),
)
const AdminActionsPage = lazy(() =>
  import('./routes/admin/AdminActionsPage').then((m) => ({ default: m.AdminActionsPage })),
)

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Suspense fallback={<RouteFallback />}>
          <Routes>
            {/* auth — sin chrome de app (AuthNavbar propio) */}
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/reset-password" element={<ResetPasswordPage />} />
            <Route path="/verify-email/sent" element={<VerifyEmailSentPage />} />
            <Route path="/verify-email" element={<VerifyEmailPage />} />
            <Route path="/account/reactivate" element={<ReactivateAccountPage />} />

            {/* app — chrome compartido */}
            <Route element={<Layout />}>
              <Route path="/" element={<LandingPage />} />
              <Route path="/products" element={<CatalogPage />} />
              <Route path="/products/:id" element={<ProductDetailPage />} />

              <Route element={<ProtectedRoute />}>
                <Route path="/products/:id/availability" element={<ProductAvailabilityPage />} />
                <Route path="/my-listings" element={<MyListingsPage />} />
                <Route path="/publish" element={<PublishPage />} />
                <Route path="/products/:id/edit" element={<EditProductPage />} />
                <Route path="/products/:id/replicate" element={<ReplicateProductPage />} />
                <Route path="/products/:id/statistics" element={<ProductStatisticsPage />} />
                <Route path="/products/:id/pauses" element={<ProductPausesPage />} />
                <Route path="/dashboard/rents" element={<RentsDashboardPage />} />
                <Route path="/dashboard/received" element={<ReceivedDashboardPage />} />
                <Route path="/rents/:rentId" element={<RentManagePage />} />
                <Route path="/rents/:rentId/review" element={<RentReviewPage />} />
                <Route path="/my-listings/reports" element={<MyReportsPage />} />
                <Route path="/my-listings/products/:productId/reports" element={<MyProductReportsPage />} />
                <Route path="/my-listings/reports/:reportId" element={<ReportRespondPage />} />
                <Route path="/favorites" element={<FavoritesPage />} />
                <Route path="/history" element={<HistoryPage />} />
                <Route path="/locations/request" element={<RequestLocationPage />} />
                <Route path="/profile" element={<ProfilePage />} />
                <Route path="/onboarding/pickup-spot" element={<PickupSpotOnboardingPage />} />
              </Route>
              <Route element={<ProtectedRoute role="ADMIN" />}>
                <Route path="/admin/users" element={<AdminUsersPage />} />
                <Route path="/admin/products" element={<AdminProductsPage />} />
                <Route path="/admin/reports" element={<AdminReportsPage />} />
                <Route path="/admin/reports/repeated" element={<AdminReportsRepeatedPage />} />
                <Route path="/admin/reports/by-product/:productId" element={<AdminReportsByProductPage />} />
                <Route path="/admin/reports/:reportId" element={<AdminReportDetailPage />} />
                <Route path="/admin/locations" element={<AdminLocationsPage />} />
                <Route path="/admin/actions" element={<AdminActionsPage />} />
              </Route>

              <Route path="*" element={<RouteNotFound />} />
            </Route>
          </Routes>
        </Suspense>
      </AuthProvider>
    </BrowserRouter>
  )
}

export default App
