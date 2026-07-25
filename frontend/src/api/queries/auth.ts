// TanStack Query hooks for anonymous auth-adjacent flows (S-F0.1).
//
// The login/refresh/redeem mechanics themselves stay in `auth/authApi.ts` +
// `auth/AuthContext.tsx` (S-D.1/D.2/D.3): those calls intentionally bypass the
// central `client` because its request interceptor would inject a Bearer
// token / overwrite the Basic auth header (see the comment atop
// `auth/authApi.ts`). This file covers everything else `/login` needs that
// DOES go through `client` — components never call axios directly, only
// hooks from `api/queries/<resource>.ts` (`00 §11`).
import { useMutation } from '@tanstack/react-query';
import { client } from '../client';

/**
 * Single "token-request" MIME (`00 §7.7`, `05 §B3.0.3`): fires the unified
 * reset-password / resend-verification / self-reactivation mail. The backend
 * decides which mail to send from the account's current state — the request
 * body and the response are identical in all three cases (anti-enumeration:
 * always `202 Accepted`, no body, whether or not the email is registered).
 */
const TOKEN_REQUEST_MIME = 'application/vnd.paw.user.token-request.v1+json';

export interface TokenRequestPayload {
  email: string;
}

async function postTokenRequest(payload: TokenRequestPayload): Promise<void> {
  await client.post('/users', payload, {
    headers: { 'Content-Type': TOKEN_REQUEST_MIME },
  });
}

/**
 * `POST /users` with the token-request MIME + `{email}`. Always resolves on
 * `202` regardless of whether the email exists — callers only need
 * `onSuccess` (used today by `ForgotPasswordModal` on `/login`; the same
 * hook covers the resend-verification and self-reactivation triggers on
 * other Ola 0 screens).
 */
export function useTokenRequestMutation() {
  return useMutation({
    mutationFn: postTokenRequest,
  });
}
