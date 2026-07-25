// Redención de "temp tokens" client-side — S-D.5.
//
// Cubre los 3 casos de `00 §7.6/§7.7` con un único mecanismo: reset de
// password, verify de cuenta y reactivación de cuenta self-deactivated. En los
// tres, el "token" ocupa el lugar de la password en el mismo `POST /api/auth`
// con Basic auth que usa `login()` (`04 §2 D-04`) — por eso reusa
// `postAuthBasic` de `./authApi` en vez de duplicar el request.
import axios from 'axios';
import { postAuthBasic } from './authApi';
import * as tokenStore from './tokenStore';

/**
 * Lanzado cuando el backend responde `410 Gone` (`01 §4.3`): el token temporal
 * ya fue consumido o expiró. Subclase tipada de `Error` (no solo un mensaje de
 * texto) para que el caller distinga este caso de un error genérico y
 * renderice el estado `TokenInvalidState` (`04 V2 §3`) en vez de un error
 * cualquiera.
 */
export class TempTokenExpiredError extends Error {
  public readonly name = 'TempTokenExpiredError';

  public constructor(message = 'El token temporal expiró o ya fue usado.') {
    super(message);
  }
}

export interface TempTokenAuthResult {
  accessToken: string;
  refreshToken: string;
}

/**
 * `200` → persiste ambos tokens (igual que `login()`, pero nunca "recordado":
 * el usuario todavía tiene que completar el flujo — setear password nueva,
 * etc. — antes de quedar logueado normalmente) y devuelve el par de tokens
 * para que el caller pueda continuar el flujo inmediatamente.
 * `410` → lanza `TempTokenExpiredError`.
 */
export async function redeemTempToken(email: string, token: string): Promise<TempTokenAuthResult> {
  try {
    const res = await postAuthBasic(email, token);
    const accessToken: string = res.headers['x-access-token'];
    const refreshToken: string = res.headers['x-refresh-token'];

    tokenStore.setRememberMe(false);
    tokenStore.setAccess(accessToken);
    tokenStore.setRefresh(refreshToken);

    return { accessToken, refreshToken };
  } catch (error) {
    if (axios.isAxiosError(error) && error.response?.status === 410) {
      throw new TempTokenExpiredError();
    }
    throw error;
  }
}
