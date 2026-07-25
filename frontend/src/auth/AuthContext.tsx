// Contexto de autenticación — S-D.3.
//
// Fuente de verdad: `tokenStore` (localStorage/sessionStorage, ver
// `tokenStore.ts`). `isAuthenticated` se deriva de la presencia del access
// token; el estado de React (`useState`) existe solo para que los componentes
// re-rendericen cuando `login`/`logout` cambian ese storage — `tokenStore` en
// sí no dispara re-renders porque no es reactivo.
import { createContext, useCallback, useContext, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import * as authApi from './authApi';
import * as tokenStore from './tokenStore';

export interface AuthContextValue {
  isAuthenticated: boolean;
  login: (email: string, password: string, rememberMe: boolean) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export interface AuthProviderProps {
  children: ReactNode;
}

export function AuthProvider({ children }: AuthProviderProps) {
  const [isAuthenticated, setIsAuthenticated] = useState<boolean>(() => tokenStore.getAccess() !== null);

  const login = useCallback(async (email: string, password: string, rememberMe: boolean) => {
    await authApi.login(email, password, rememberMe);
    setIsAuthenticated(true);
  }, []);

  const logout = useCallback(() => {
    tokenStore.clear();
    setIsAuthenticated(false);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({ isAuthenticated, login, logout }),
    [isAuthenticated, login, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (ctx === null) {
    throw new Error('useAuth debe usarse dentro de un <AuthProvider>.');
  }
  return ctx;
}
