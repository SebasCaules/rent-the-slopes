// Login por Basic auth (email:password) — S-D.1.
//
// Usa axios "pelado" (no el client central de `api/client.ts`): el interceptor
// de request de ese client agrega `Authorization: Bearer <access>` cuando hay
// un token guardado en storage, lo que pisaría el header Basic de este
// endpoint. `btoa` (base64) es obligatorio — nunca mandar `email:password`
// crudo (`00 §6 R24`). Los tokens llegan por los headers de la respuesta
// (`x-access-token` / `x-refresh-token`), nunca por el body (`00 §6 R25`);
// axios normaliza los nombres de header leídos a minúsculas.
import axios from 'axios';
import type { AxiosResponse } from 'axios';
import * as tokenStore from './tokenStore';
import { setRefreshTokens } from './refresh';

/**
 * `POST /api/auth` con `Authorization: Basic base64(email:secreto)`. Compartida
 * por `login()` (el secreto es la password) y `redeemTempToken()` (S-D.5 — el
 * secreto es un token temporal de reset/verify/reactivación) porque es el mismo
 * mecanismo del lado del servidor (`00 §7`).
 */
export async function postAuthBasic(email: string, secret: string): Promise<AxiosResponse> {
  return axios.post('/api/auth', null, {
    headers: { Authorization: `Basic ${btoa(`${email}:${secret}`)}` },
  });
}

/**
 * `rememberMe=true` persiste los tokens en `localStorage` (sobrevive el cierre
 * del browser); `false` los persiste en `sessionStorage`. Ver `tokenStore.ts`.
 */
export async function login(email: string, password: string, rememberMe: boolean): Promise<void> {
  const res = await postAuthBasic(email, password);

  tokenStore.setRememberMe(rememberMe);
  tokenStore.setAccess(res.headers['x-access-token']);
  tokenStore.setRefresh(res.headers['x-refresh-token']);
}

/**
 * Refresh-by-retry real (N0-5), invocada por el interceptor de `api/client.ts`
 * a través de la indirección de `./refresh`. Manda el refresh token vigente
 * (`tokenStore.getRefresh()`) como `Authorization: Bearer <refresh>` contra
 * `POST /api/auth` con axios "pelado" — nunca con el `client` central, porque
 * su interceptor de request inyectaría el *access* token y pisaría este
 * header. El refresh es single-use (`00 §6 R27`): ante `200` rota **ambos**
 * tokens (persiste los nuevos de los headers de respuesta) antes de devolver
 * el control, así el reintento en `client.ts` ya lee el access token nuevo.
 */
export async function refreshTokens(): Promise<void> {
  const refreshToken = tokenStore.getRefresh();
  if (!refreshToken) {
    throw new Error('No hay refresh token disponible.');
  }

  const res = await axios.post('/api/auth', null, {
    headers: { Authorization: `Bearer ${refreshToken}` },
  });

  tokenStore.setAccess(res.headers['x-access-token']);
  tokenStore.setRefresh(res.headers['x-refresh-token']);
}

// Registro en producción: reemplaza el placeholder de `./refresh` por la
// implementación real ni bien este módulo se importa (ver `main.tsx`).
setRefreshTokens(refreshTokens);
