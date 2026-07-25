// Local JWT payload decoder — S-07 (`design-sync/plan_hallazgos-app-desde-design-sync.md`).
//
// SIN verificación de firma. Es UX-only: el backend (`01 §3.2
// JwtTokenService`) es la autoridad real y re-valida el token en cada
// request — este módulo solo evita el parpadeo de una pantalla / menú que el
// backend de todos modos va a rechazar (ocultar el link de Admin, gatear una
// ruta por rol, resolver el id "self" del claim `uid` sin pegarle al
// backend). Nunca usar esto para una decisión de autorización real.
//
// Single source of truth: reemplaza los 3 decoders duplicados que vivían en
// `auth/ProtectedRoute.tsx`, `components/Navbar.tsx` y
// `api/queries/users.ts::getCurrentUserId`.
//
// Claims emitidos por `JwtTokenService`: `sub` (email), `uid` (userId
// numérico), `roles` (`List<ROLE_*>`, p. ej. `["ROLE_ADMIN"]`), `locale`,
// `typ` (`access`|`refresh`). Se tolera además un claim singular `role`
// (string o array) por si el nombre difiere en algún token viejo.

export interface JwtPayload {
  sub?: string;
  uid?: number | string;
  roles?: string | string[];
  role?: string | string[];
  locale?: string;
  typ?: string;
  [key: string]: unknown;
}

function base64UrlToBase64(segment: string): string {
  const base64 = segment.replace(/-/g, '+').replace(/_/g, '/');
  const paddingLength = (4 - (base64.length % 4)) % 4;
  return base64 + '='.repeat(paddingLength);
}

/** Decodifica el payload (2do segmento) de un JWT, SIN verificar la firma. `null` si está malformado. */
export function decodeJwtPayload(token: string): JwtPayload | null {
  const payloadSegment = token.split('.')[1];
  if (!payloadSegment) {
    return null;
  }
  try {
    const decoded = atob(base64UrlToBase64(payloadSegment));
    return JSON.parse(decoded) as JwtPayload;
  } catch {
    return null;
  }
}

/**
 * Claim de rol, tolerante a variantes: primario `roles` (array, p. ej.
 * `["ROLE_ADMIN"]`), con fallback al claim singular `role` (string o array).
 */
export function decodeRolesFromToken(token: string): string[] {
  const payload = decodeJwtPayload(token);
  if (!payload) {
    return [];
  }
  const claim = payload.roles ?? payload.role;
  if (!claim) {
    return [];
  }
  return Array.isArray(claim) ? claim : [claim];
}

/** `true` si el token trae `role`, "pelado" (`ADMIN`) o con prefijo (`ROLE_ADMIN`). */
export function hasRole(token: string, role: string): boolean {
  const roles = decodeRolesFromToken(token);
  return roles.includes(role) || roles.includes(`ROLE_${role}`);
}

/** Decodifica el claim numérico `uid` (id del usuario "self"). `null` si falta o es inválido. */
export function decodeUserId(token: string): number | null {
  const payload = decodeJwtPayload(token);
  if (payload?.uid == null) {
    return null;
  }
  const uid = typeof payload.uid === 'string' ? Number(payload.uid) : payload.uid;
  return Number.isFinite(uid) ? uid : null;
}
