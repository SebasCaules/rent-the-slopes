// Registro — S-F0.2 (`04 V2 §2`, `05 §S-F0.2`). `POST /users` con body
// `{name,surname,email,password,confirmPassword,identityChoice?,adminInviteToken?}`.
// Usa el `client` central (no axios pelado) — esta request es anónima, sin
// `Authorization: Bearer`, así que el interceptor de `api/client.ts` no
// interfiere (no hay access token guardado todavía).
//
// Shapes de error (`01 §4.3`):
//   - `400` → `ErrorDto[]` genérico (`{field, errorMessage, errorCode}`), uno por
//     campo inválido — mapeado a los inputs por `field`.
//   - `409 IDENTITY_CONFLICT` → body ENRIQUECIDO (no el array `ErrorDto[]`):
//     `{errorCode:"IDENTITY_CONFLICT", existingName, existingSurname, newName, newSurname}`
//     (`04 §2` linea 311, `05 §S-F0.2`) — abre `IdentityConflictModal`.
//   - `410 Gone` → invite token inválido/consumido/expirado; sin body relevante.
import { useMutation } from '@tanstack/react-query';
import type { AxiosError, AxiosResponse } from 'axios';
import { client } from '../client';

/** Valores exactos de `IdentityChoice.getValue()` (`models/.../enums/IdentityChoice.java`) — se mandan tal cual, sin transformación. */
export const IDENTITY_CHOICE = {
  EXISTING: 'EXISTING',
  NEW: 'NEW',
} as const;

export type IdentityChoiceValue = (typeof IDENTITY_CHOICE)[keyof typeof IDENTITY_CHOICE];

export interface RegisterRequestBody {
  name: string;
  surname: string;
  email: string;
  password: string;
  confirmPassword: string;
  identityChoice?: IdentityChoiceValue;
  adminInviteToken?: string;
}

/** `ErrorDto` genérico (`01 §4.3`) — los tres campos son opcionales del lado del wire (`@JsonInclude(NON_NULL)`). */
export interface ErrorDto {
  field?: string;
  errorMessage?: string;
  errorCode?: string;
}

/** Body enriquecido del `409 IDENTITY_CONFLICT` — NO es un `ErrorDto[]`. */
export interface IdentityConflictBody {
  errorCode: 'IDENTITY_CONFLICT';
  existingName: string;
  existingSurname: string;
  newName: string;
  newSurname: string;
}

export function useRegisterMutation() {
  return useMutation<AxiosResponse<void>, AxiosError, RegisterRequestBody>({
    mutationFn: (payload) => client.post<void>('/users', payload),
  });
}

/** Type guard para el body enriquecido del 409 de conflicto de identidad. */
export function isIdentityConflictBody(data: unknown): data is IdentityConflictBody {
  return (
    !!data &&
    typeof data === 'object' &&
    (data as { errorCode?: unknown }).errorCode === 'IDENTITY_CONFLICT'
  );
}

/** `400 ErrorDto[]` → `{field: errorMessage}` para pintar cada error debajo de su input. Los `errorMessage` ya vienen localizados por el backend (header `Accept-Language`) — no se reinterpretan acá. */
export function extractFieldErrors(data: unknown): Record<string, string> {
  if (!Array.isArray(data)) {
    return {};
  }
  const result: Record<string, string> = {};
  for (const entry of data as ErrorDto[]) {
    if (entry && typeof entry.field === 'string' && typeof entry.errorMessage === 'string') {
      result[entry.field] = entry.errorMessage;
    }
  }
  return result;
}
