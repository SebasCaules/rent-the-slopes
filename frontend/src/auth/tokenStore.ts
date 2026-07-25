// Almacenamiento de tokens — localStorage o sessionStorage según "recordarme".
// Claves exactas acordadas (decisión N0): rts-access-token / rts-refresh-token.
//
// S-D.1 (login) llama `setRememberMe(rememberMe)` antes de persistir los tokens:
// `true` → localStorage (sobrevive el cierre del browser); `false` →
// sessionStorage (se borra al cerrar la pestaña). Es una decisión puramente
// client-side (no hay campo de servidor equivalente, `04 V2 §1`), así que el
// flag se guarda a su vez en localStorage (bajo su propia key) para sobrevivir
// un reload de página — así una escritura posterior (p. ej. el refresh de
// S-D.2) va al mismo storage sin que el caller tenga que repetir el flag.
// Las lecturas (`getAccess`/`getRefresh`) buscan en ambos storages, así que
// funcionan sin conocer el flag.

const ACCESS_TOKEN_KEY = 'rts-access-token';
const REFRESH_TOKEN_KEY = 'rts-refresh-token';
const REMEMBER_ME_KEY = 'rts-remember-me';

function activeStorage(): Storage {
  return localStorage.getItem(REMEMBER_ME_KEY) === 'true' ? localStorage : sessionStorage;
}

export function setRememberMe(remember: boolean): void {
  if (remember) {
    localStorage.setItem(REMEMBER_ME_KEY, 'true');
  } else {
    localStorage.removeItem(REMEMBER_ME_KEY);
  }
}

export function getAccess(): string | null {
  return localStorage.getItem(ACCESS_TOKEN_KEY) ?? sessionStorage.getItem(ACCESS_TOKEN_KEY);
}

export function setAccess(value: string): void {
  activeStorage().setItem(ACCESS_TOKEN_KEY, value);
}

export function getRefresh(): string | null {
  return localStorage.getItem(REFRESH_TOKEN_KEY) ?? sessionStorage.getItem(REFRESH_TOKEN_KEY);
}

export function setRefresh(value: string): void {
  activeStorage().setItem(REFRESH_TOKEN_KEY, value);
}

export function clear(): void {
  localStorage.removeItem(ACCESS_TOKEN_KEY);
  localStorage.removeItem(REFRESH_TOKEN_KEY);
  localStorage.removeItem(REMEMBER_ME_KEY);
  sessionStorage.removeItem(ACCESS_TOKEN_KEY);
  sessionStorage.removeItem(REFRESH_TOKEN_KEY);
}
