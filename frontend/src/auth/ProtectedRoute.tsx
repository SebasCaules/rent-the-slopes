// Route guard — S-D.3.
//
// Gatea por presencia del access token (`tokenStore`) y, si se pasa `role`,
// por el claim de rol decodificado del payload del JWT — decodificación local
// SIN verificar firma (la verificación real la hace el backend en cada
// request; esto es solo UX para evitar el parpadeo de una pantalla que el
// backend de todos modos va a rechazar con 403 — `04 §2 R6`).
//
// Claim de rol: el backend (`01 §3.2 JwtTokenService`) emite
// `roles: List<ROLE_*>` (p. ej. `["ROLE_ADMIN"]`) — ese es el nombre de claim
// PRIMARIO asumido acá. Se tolera además un claim singular `role` (string o
// array) por si el nombre difiere. El prop `role` de este componente se pasa
// en forma "pelada" (`role="ADMIN"`), así que se compara tanto contra el
// valor pelado como contra el valor con prefijo `ROLE_`.
import { Navigate, Outlet, useLocation } from 'react-router-dom';
import * as tokenStore from './tokenStore';

interface DecodedTokenPayload {
  roles?: string | string[];
  role?: string | string[];
}

function base64UrlToBase64(segment: string): string {
  const base64 = segment.replace(/-/g, '+').replace(/_/g, '/');
  const paddingLength = (4 - (base64.length % 4)) % 4;
  return base64 + '='.repeat(paddingLength);
}

function decodeRolesFromToken(token: string): string[] {
  const payloadSegment = token.split('.')[1];
  if (!payloadSegment) {
    return [];
  }

  try {
    const decoded = atob(base64UrlToBase64(payloadSegment));
    const payload = JSON.parse(decoded) as DecodedTokenPayload;
    const claim = payload.roles ?? payload.role;
    if (!claim) {
      return [];
    }
    return Array.isArray(claim) ? claim : [claim];
  } catch {
    return [];
  }
}

function hasRequiredRole(token: string, requiredRole: string): boolean {
  const roles = decodeRolesFromToken(token);
  return roles.includes(requiredRole) || roles.includes(`ROLE_${requiredRole}`);
}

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

  if (role && !hasRequiredRole(accessToken, role)) {
    // Placeholder mínimo — S-E.4 lo reemplaza por el ErrorPage 403 compartido.
    return <div data-testid="forbidden-fallback">403</div>;
  }

  return <Outlet />;
}
