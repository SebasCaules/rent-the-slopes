// Punto de indirección para el refresh de tokens.
// `client.ts` importa `refreshTokens` de acá y la invoca en el interceptor de response
// (refresh-by-retry, ver decisión N0-5). Este módulo empieza como placeholder: S-D.2
// reemplaza la implementación real vía `setRefreshTokens(...)` sin tocar `client.ts`.

export let refreshTokens: () => Promise<void> = () => {
  throw new Error('not implemented');
};

export function setRefreshTokens(fn: () => Promise<void>): void {
  refreshTokens = fn;
}
