// Punto de indirección para el refresh de tokens.
// `client.ts` importa `refreshTokens` de acá y la invoca en el interceptor de response
// (refresh-by-retry, ver decisión N0-5). Este módulo empieza como placeholder: S-D.2
// reemplaza la implementación real vía `setRefreshTokens(...)` sin tocar `client.ts`.

let implementation: () => Promise<void> = () => {
  throw new Error('not implemented');
};

// Single-flight (SEC-01): el refresh token es single-use/rotante (`00 §6 R27`) — si
// dos o más requests reciben un 401 concurrente (p. ej. una pantalla que dispara
// varias queries en paralelo), cada uno llamando `refreshTokens()` por su cuenta
// dispararía múltiples `POST /api/auth` con el MISMO refresh token todavía no
// rotado; el backend acepta el primero y rechaza los siguientes. Cacheamos acá la
// promesa en curso para que toda llamada concurrente espere el mismo refresh en
// vez de disparar uno nuevo, y la liberamos al resolver/rechazar.
let inFlightRefresh: Promise<void> | null = null;

export function refreshTokens(): Promise<void> {
  if (!inFlightRefresh) {
    inFlightRefresh = implementation().finally(() => {
      inFlightRefresh = null;
    });
  }
  return inFlightRefresh;
}

export function setRefreshTokens(fn: () => Promise<void>): void {
  implementation = fn;
}
