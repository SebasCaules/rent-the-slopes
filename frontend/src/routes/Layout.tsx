// Layout compartido de la app (integración del orquestador, S-F1.0): monta el
// chrome (Navbar + Footer) y el ToastProvider UNA sola vez (FX-16) alrededor de
// las rutas hijas. Las pantallas de auth (AuthNavbar propio) quedan fuera.
import { Outlet, useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { Navbar } from '../components/Navbar'
import { Footer } from '../components/Footer'
import { ToastProvider } from '../components/ToastProvider'
import { useAuth } from '../auth/AuthContext'
import { getCurrentUserId, useSelfUser } from '../api/queries/users'

export function Layout() {
  const { t } = useTranslation('navbar')
  const { t: tFooter } = useTranslation('footer')
  const { t: tCommon } = useTranslation('common')
  const { isAuthenticated, logout } = useAuth()
  const navigate = useNavigate()
  const userId = isAuthenticated ? getCurrentUserId() : null
  const { data: self } = useSelfUser(userId)

  return (
    <ToastProvider closeLabel={tCommon('common.close')}>
      <Navbar
        user={
          isAuthenticated && self
            ? {
                name: self.name,
                avatarUrl: self.profilePictureImageId != null ? `/api/images/${self.profilePictureImageId}` : undefined,
              }
            : null
        }
        onLogout={() => {
          logout()
          navigate('/login')
        }}
        logoAlt={t('navbar.logoAlt')}
        tagline={t('navbar.tagline', { defaultValue: 'NO GEAR? NO PROBLEM' })}
        menuToggleLabel={t('navbar.menu.toggle')}
        homeLabel={t('navbar.home')}
        catalogLabel={t('navbar.catalog')}
        publishLabel={t('navbar.publish')}
        profileLabel={t('navbar.profile')}
        avatarAlt={t('navbar.avatar.alt')}
        myListingsLabel={t('navbar.myListings')}
        myRentalsLabel={t('navbar.myRentals')}
        requestsLabel={t('navbar.requests')}
        favoritesLabel={t('navbar.favorites')}
        myHistoryLabel={t('navbar.myHistory')}
        adminLabel={t('navbar.admin')}
        loginLabel={t('navbar.login')}
        logoutLabel={t('navbar.logout')}
      />
      <Outlet />
      <Footer
        logoAlt={tFooter('footer.logoAlt')}
        brandDescription={tFooter('footer.brand.description')}
        exploreTitle={tFooter('footer.explore.title')}
        homeLabel={tFooter('footer.links.home')}
        catalogLabel={tFooter('footer.links.catalog')}
        publishLabel={tFooter('footer.links.publish')}
        accountTitle={tFooter('footer.account.title')}
        profileLabel={tFooter('footer.links.profile')}
        favoritesLabel={tFooter('footer.links.favorites')}
        myHistoryLabel={tFooter('footer.links.my-history')}
        rentalsTitle={tFooter('footer.rentals.title')}
        myRentsLabel={tFooter('footer.links.my-rents')}
        myProductsRentsLabel={tFooter('footer.links.my-products-rents')}
        myListingsLabel={tFooter('footer.links.my-listings')}
        copyright={tFooter('footer.copyright')}
      />
    </ToastProvider>
  )
}
