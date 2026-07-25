// Shared axios error-shape helpers (S-F0.1 fix, finding "baja"). Isolates the
// `axios` import behind a small module so screen components (`LoginPage`)
// consume typed guards instead of importing `axios` directly just to call
// `axios.isAxiosError` — mirrors the `ErrorDto`/`ErrorDto[]` shape documented
// in `api/client.ts` (`errorPageProps`): most mappers return a single
// `ErrorDto`, some (400 validation, the JWT filter's 401) wrap it in an array.
import axios from 'axios';

export interface ErrorDtoLike {
  field?: string;
  errorMessage?: string;
  errorCode?: string;
}

function asErrorDtoArray(data: unknown): ErrorDtoLike[] {
  if (Array.isArray(data)) {
    return data as ErrorDtoLike[];
  }
  if (data && typeof data === 'object') {
    return [data as ErrorDtoLike];
  }
  return [];
}

/** True when `error` is an `AxiosError` whose response has the given HTTP status. */
export function isHttpStatus(error: unknown, status: number): boolean {
  return axios.isAxiosError(error) && error.response?.status === status;
}

/**
 * Reads the raw response body off an `AxiosError`, `undefined` for anything else (network
 * error, non-axios throw). For callers that need the body shape itself (e.g. a 409
 * conflict body that is not an `ErrorDto[]`) rather than a single field/errorCode lookup —
 * pair with `isHttpStatus` to gate on the expected status first.
 */
export function getResponseData<T = unknown>(error: unknown): T | undefined {
  if (!axios.isAxiosError(error)) {
    return undefined;
  }
  return error.response?.data as T | undefined;
}

/**
 * Reads `errorCode` off a mapper's response body — most mappers return a single
 * `ErrorDto`, some (401 from the JWT filter, login 401) wrap it in an array.
 */
export function extractErrorCode(error: unknown): string | undefined {
  if (!axios.isAxiosError(error)) {
    return undefined;
  }
  return asErrorDtoArray(error.response?.data).find((item) => typeof item.errorCode === 'string')?.errorCode;
}

/** Reads the `errorMessage` for a given `field` out of a 400 `ErrorDto[]` body. */
export function extractFieldError(error: unknown, field: string): string | undefined {
  if (!axios.isAxiosError(error)) {
    return undefined;
  }
  return asErrorDtoArray(error.response?.data).find((item) => item.field === field)?.errorMessage;
}
