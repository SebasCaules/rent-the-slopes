// Vendor MIME types shared across `api/queries/*` (`00 §7.7`).
//
// Single source of truth for MIME literals that appear in more than one
// resource module — avoids the drift that produced API-02 (a lone `-` vs `.`
// typo in `adminUsers.ts` meant that call site never matched the backend's
// `@Consumes`).

/**
 * Único MIME de "token-request" (`00 §7.7`, `05-execution-runbook.md` B3.0.3):
 * un solo disparador para reset de password / reenvío de verificación /
 * reactivación de cuenta — el backend decide qué mail manda según el estado
 * de la cuenta. Usado por `auth.ts`, `resetPassword.ts`, `reactivate.ts` y
 * `adminUsers.ts` (trigger de reset desde el panel admin).
 */
export const TOKEN_REQUEST_MIME = 'application/vnd.paw.user.token-request.v1+json';
