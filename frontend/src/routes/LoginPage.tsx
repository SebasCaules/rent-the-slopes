// Login mínimo — S-D.4 (mecánica de auth de punta a punta, SIN el diseño
// final: la Pieza 4, `04 V2 §1`, construye el contenido/markup definitivo).
// Llama `login()` (S-D.1, vía `useAuth()`) y navega a `next` (query param,
// default `/`) al resolver con éxito.
import { useState } from 'react';
import type { FormEvent } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { useDocumentTitle } from './useDocumentTitle';

export function LoginPage() {
  useDocumentTitle('login.title');

  const { login } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const next = searchParams.get('next') ?? '/';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await login(email, password, rememberMe);
      navigate(next, { replace: true });
    } catch {
      setError('No pudimos iniciar sesión. Revisá tu email y tu contraseña.');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} aria-label="login">
      <h1>Iniciar sesión</h1>

      {error && <p role="alert">{error}</p>}

      <label htmlFor="login-email">Email</label>
      <input
        id="login-email"
        type="email"
        name="email"
        autoComplete="email"
        value={email}
        onChange={(event) => setEmail(event.target.value)}
        required
      />

      <label htmlFor="login-password">Contraseña</label>
      <input
        id="login-password"
        type="password"
        name="password"
        autoComplete="current-password"
        value={password}
        onChange={(event) => setPassword(event.target.value)}
        required
      />

      <label htmlFor="login-remember-me">
        <input
          id="login-remember-me"
          type="checkbox"
          name="rememberMe"
          checked={rememberMe}
          onChange={(event) => setRememberMe(event.target.checked)}
        />
        Recordarme
      </label>

      <button type="submit" disabled={submitting}>
        Iniciar sesión
      </button>
    </form>
  );
}
