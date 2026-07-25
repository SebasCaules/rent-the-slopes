// Router raíz — AuthProvider + Layout compartido (Navbar/Footer/ToastProvider,
// FX-16) para las pantallas de la app; las de auth usan su AuthNavbar propio.
// Rutas integradas por el orquestador al cierre de cada ola (Olas 0 y 1).
import { BrowserRouter, Route, Routes } from 'react-router-dom'
import { AuthProvider } from './auth/AuthContext'
import { ProtectedRoute } from './auth/ProtectedRoute'
import { RouteNotFound } from './routes/error/RouteNotFound'
import { Layout } from './routes/Layout'
import { LoginPage } from './routes/auth/LoginPage'
import { RegisterPage } from './routes/auth/RegisterPage'
import { ResetPasswordPage } from './routes/auth/ResetPasswordPage'
import { VerifyEmailSentPage } from './routes/auth/VerifyEmailSentPage'
import { VerifyEmailPage } from './routes/auth/VerifyEmailPage'
import { ReactivateAccountPage } from './routes/auth/ReactivateAccountPage'
import { ProfilePage } from './routes/profile/ProfilePage'
import { PickupSpotOnboardingPage } from './routes/onboarding/PickupSpotOnboardingPage'
import { AdminUsersPage } from './routes/admin/AdminUsersPage'
import { LandingPage } from './routes/landing/LandingPage'
import { CatalogPage } from './routes/catalog/CatalogPage'
import { ProductDetailPage } from './routes/products/ProductDetailPage'
import { ProductAvailabilityPage } from './routes/products/ProductAvailabilityPage'
import { MyListingsPage } from './routes/my-listings/MyListingsPage'
import { PublishPage } from './routes/publish/PublishPage'
import { EditProductPage } from './routes/products/EditProductPage'
import { ReplicateProductPage } from './routes/products/ReplicateProductPage'
import { ProductStatisticsPage } from './routes/products/ProductStatisticsPage'
import { ProductPausesPage } from './routes/products/ProductPausesPage'
import { FavoritesPage } from './routes/favorites/FavoritesPage'
import { HistoryPage } from './routes/history/HistoryPage'
import { RequestLocationPage } from './routes/locations/RequestLocationPage'
import { RentsDashboardPage } from './routes/dashboard/RentsDashboardPage'
import { ReceivedDashboardPage } from './routes/dashboard/ReceivedDashboardPage'
import { RentManagePage } from './routes/rents/RentManagePage'
import { RentReviewPage } from './routes/rents/RentReviewPage'
import { AdminProductsPage } from './routes/admin/AdminProductsPage'
import { AdminReportsPage } from './routes/admin/AdminReportsPage'
import { AdminReportsRepeatedPage } from './routes/admin/AdminReportsRepeatedPage'
import { AdminReportsByProductPage } from './routes/admin/AdminReportsByProductPage'
import { AdminReportDetailPage } from './routes/admin/AdminReportDetailPage'
import { AdminLocationsPage } from './routes/admin/AdminLocationsPage'
import { AdminActionsPage } from './routes/admin/AdminActionsPage'
import { MyReportsPage } from './routes/my-listings/MyReportsPage'
import { MyProductReportsPage } from './routes/my-listings/MyProductReportsPage'
import { ReportRespondPage } from './routes/my-listings/ReportRespondPage'

function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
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
      </AuthProvider>
    </BrowserRouter>
  )
}

export default App
