// Instancia central de axios. Único punto de la app que habla con la API — los
// componentes consumen hooks de TanStack Query (api/queries/<recurso>.ts), nunca
// axios directo (00 §11 separación de concerns).
import axios from 'axios';
import type { AxiosError, InternalAxiosRequestConfig } from 'axios';
import i18n from 'i18next';
import { clear as clearTokens, getAccess } from '../auth/tokenStore';
import { refreshTokens } from '../auth/refresh';
import type { ErrorPageCode, ErrorPageProps } from '../components/ErrorPage';

// Flag propia para evitar loops de refresh: cada request se reintenta a lo sumo una vez.
type RetriableRequestConfig = InternalAxiosRequestConfig & { _retried?: boolean };

export const client = axios.create({ baseURL: '/api' });

client.interceptors.request.use((config) => {
  const accessToken = getAccess();
  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`;
  }
  // El backend localiza los mensajes de error por este header (00 §11 R41).
  config.headers['Accept-Language'] = i18n.language ?? 'es';
  return config;
});

client.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const config = error.config as RetriableRequestConfig | undefined;
    const status = error.response?.status;

    // Refresh-by-retry (N0-5): solo en 401 y solo una vez por request.
    // 403 nunca refresca — se propaga tal cual.
    if (status === 401 && config && !config._retried) {
      config._retried = true;

      try {
        await refreshTokens();
      } catch {
        // SEC-02: el refresh mismo falló (refresh token inválido/expirado, o
        // rotado por otra request concurrente). Limpiamos los tokens viejos
        // para no quedar en un estado "autenticado pero roto" reintentando
        // para siempre, y propagamos el 401 ORIGINAL (no el error del
        // refresh) — el consumidor (TanStack Query / ProtectedRoute en el
        // próximo render) es quien decide redirigir a /login.
        clearTokens();
        return Promise.reject(error);
      }

      const accessToken = getAccess();
      if (accessToken) {
        config.headers.Authorization = `Bearer ${accessToken}`;
      }

      return client(config);
    }

    return Promise.reject(error);
  },
);

// ---------------------------------------------------------------------------
// errorPageProps — mapeo AxiosError -> props de <ErrorPage/> (S-F0.8, `05 §S-F0.8`).
// ---------------------------------------------------------------------------
//
// Shape del body de error que devuelven los `ExceptionMapper`s del backend
// (`01 §4.3`): un `ErrorDto` único (`{ field?, errorMessage?, errorCode? }`) para
// la mayoría de las excepciones, o un array de `ErrorDto` para errores de
// validación (400, uno por campo) — algunos mappers de status "planos" (401 del
// filtro JWT, 409 `USER_EXISTS`) también lo devuelven envuelto en un array en la
// práctica. Este helper solo necesita `errorCode`, así que lo busca en ambas formas.
interface ErrorDtoLike {
  field?: string;
  errorMessage?: string;
  errorCode?: string;
}

const ERROR_PAGE_CODES: readonly number[] = [400, 403, 404, 409, 413, 500];

function isErrorPageCode(status: number | undefined): status is ErrorPageCode {
  return status !== undefined && ERROR_PAGE_CODES.includes(status);
}

function hasErrorCode(value: unknown): value is ErrorDtoLike {
  return !!value && typeof value === 'object' && typeof (value as ErrorDtoLike).errorCode === 'string';
}

function extractErrorCode(data: unknown): string | undefined {
  if (Array.isArray(data)) {
    return data.find(hasErrorCode)?.errorCode;
  }
  return hasErrorCode(data) ? data.errorCode : undefined;
}

/**
 * Mapea el `error` de una query/mutation de TanStack (un `AxiosError`, típicamente)
 * a las props de `<ErrorPage/>`. Devuelve `undefined` si no es un error de axios o
 * si el status no es uno de los 6 que `ErrorPage` sabe renderizar (400/403/404/409/
 * 413/500) — el caller decide qué hacer en ese caso (loading state, rethrow, etc).
 *
 * El único status con sub-variantes es el 409: si el body trae
 * `errorCode: "PICKUP_SPOT_CONFLICT"` (`MissingPickupSpotExceptionMapper`) resuelve
 * a la variante `pickupSpot` (claves `error.409.pickupSpot.*`); cualquier otro 409
 * (o sin ese `errorCode`) cae en la variante genérica.
 */
export function errorPageProps(error: unknown): ErrorPageProps | undefined {
  if (!axios.isAxiosError(error)) {
    return undefined;
  }

  const status = error.response?.status;
  if (!isErrorPageCode(status)) {
    return undefined;
  }

  if (status === 409 && extractErrorCode(error.response?.data) === 'PICKUP_SPOT_CONFLICT') {
    return { code: 409, variant: 'pickupSpot' };
  }

  return { code: status };
}
