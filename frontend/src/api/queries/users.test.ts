// `parseApiErrors`/`fieldError`/`generalError` — el helper compartido de mapeo
// `ErrorDto[]` -> campos de form reusado por ~14 pantallas (RegisterPage aparte,
// que tiene su propio `extractFieldErrors` en `api/queries/register.ts` para el
// caso enriquecido de `409 IDENTITY_CONFLICT`). Test unitario puro: no depende
// de red/MSW, solo de la forma del objeto que `axios.isAxiosError` reconoce
// (`{ isAxiosError: true, response }`) — ver `client.test.ts`/`errors.ts` para
// el mismo patrón contra axios real.
import { describe, expect, it } from 'vitest';
import { fieldError, generalError, parseApiErrors } from './users';
import type { ApiFieldError } from './users';

function fakeAxiosError(status: number, data: unknown): unknown {
  return { isAxiosError: true, response: { status, data } };
}

describe('parseApiErrors', () => {
  it('returns the ErrorDto[] as-is for a 400 validation body (one entry per field)', () => {
    const body: ApiFieldError[] = [
      { field: 'email', errorMessage: 'Formato de email inválido.' },
      { field: 'password', errorMessage: 'La contraseña es muy corta.' },
    ];

    const result = parseApiErrors(fakeAxiosError(400, body));

    expect(result).toEqual(body);
  });

  it('normalizes a single ErrorDto object (no array) into a one-element array', () => {
    const body: ApiFieldError = { errorMessage: 'No tenés permiso para hacer esto.' };

    const result = parseApiErrors(fakeAxiosError(403, body));

    expect(result).toEqual([body]);
  });

  it('preserves errorCode on the parsed entries', () => {
    const body: ApiFieldError[] = [
      { field: 'cbu', errorMessage: 'CBU inválido.', errorCode: 'INVALID_CBU' },
    ];

    const result = parseApiErrors(fakeAxiosError(400, body));

    expect(result[0].errorCode).toBe('INVALID_CBU');
  });

  it('returns [] when the response body is not an ErrorDto shape (no errorMessage, not an array)', () => {
    const result = parseApiErrors(fakeAxiosError(500, { message: 'Internal Server Error' }));

    expect(result).toEqual([]);
  });

  it('returns [] when the response body is missing entirely', () => {
    const result = parseApiErrors({ isAxiosError: true, response: undefined });

    expect(result).toEqual([]);
  });

  it('returns [] when the error is not an AxiosError at all (e.g. a network error)', () => {
    const result = parseApiErrors(new Error('Network Error'));

    expect(result).toEqual([]);
  });
});

describe('fieldError', () => {
  it('returns the message for the matching field', () => {
    const errors: ApiFieldError[] = [
      { field: 'email', errorMessage: 'Formato inválido.' },
      { field: 'password', errorMessage: 'Muy corta.' },
    ];

    expect(fieldError(errors, 'email')).toBe('Formato inválido.');
    expect(fieldError(errors, 'password')).toBe('Muy corta.');
  });

  it('returns undefined when no entry matches the field', () => {
    const errors: ApiFieldError[] = [{ field: 'email', errorMessage: 'Formato inválido.' }];

    expect(fieldError(errors, 'surname')).toBeUndefined();
  });

  it('supports indexed field paths (e.g. specialPrices[0].priceTo)', () => {
    const errors: ApiFieldError[] = [
      { field: 'specialPrices[0].priceTo', errorMessage: 'priceTo debe ser posterior a priceFrom.' },
    ];

    expect(fieldError(errors, 'specialPrices[0].priceTo')).toBe('priceTo debe ser posterior a priceFrom.');
  });
});

describe('generalError', () => {
  it('returns the message of the entry with no field (form-level/conflict error)', () => {
    const errors: ApiFieldError[] = [{ errorMessage: 'El email ya está registrado.' }];

    expect(generalError(errors)).toBe('El email ya está registrado.');
  });

  it('returns undefined when every entry has a field (no general error present)', () => {
    const errors: ApiFieldError[] = [{ field: 'email', errorMessage: 'Formato inválido.' }];

    expect(generalError(errors)).toBeUndefined();
  });

  it('returns undefined for an empty array', () => {
    expect(generalError([])).toBeUndefined();
  });
});
