// Route guard — S-D.3.
//
// Gatea por presencia del access token (`tokenStore`) y, si se pasa `role`,
// por el claim de rol decodificado del payload del JWT — decodificación local
// SIN verificar firma (la verificación real la hace el backend en cada
// request; esto es solo UX para evitar el parpadeo de una pantalla que el
// backend de todos modos va a rechazar con 403 — `04 §2 R6`). Decoder
// compartido: `auth/jwt.ts` (S-07) — ver ese módulo para el detalle de
// claims tolerados. El prop `role` de este componente se pasa en forma
// "pelada" (`role="ADMIN"`); `hasRole` compara tanto contra el valor pelado
// como contra el valor con prefijo `ROLE_`.
import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { hasRole } from './jwt';
import * as tokenStore from './tokenStore';

export interface ProtectedRouteProps {
  role?: string;
}

export function ProtectedRoute({ role }: ProtectedRouteProps) {
  const location = useLocation();
  const accessToken = tokenStore.getAccess();

  if (!accessToken) {
    const next = encodeURIComponent(`${location.pathname}${location.search}`);
    return <Navigate to={`/login?next=${next}`} replace />;
  }

  if (role && !hasRole(accessToken, role)) {
    // Placeholder mínimo — S-E.4 lo reemplaza por el ErrorPage 403 compartido.
    return <div data-testid="forbidden-fallback">403</div>;
  }

  return <Outlet />;
}
