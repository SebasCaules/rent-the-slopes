// Registro — stub S-D.4. Dispara `POST /api/users` con el email crudo; el
// manejo completo de conflictos de identidad (409 USER_EXISTS, verificación,
// etc.) llega recién en la Pieza 4 (`04 V2 §2`). Usa el `client` central (no
// axios pelado) porque este POST no lleva `Authorization: Basic` — es una
// request anónima común.
import { useState } from 'react';
import type { FormEvent } from 'react';
import { client } from '../api/client';
import { useDocumentTitle } from './useDocumentTitle';

type SubmitStatus = 'idle' | 'submitting' | 'done' | 'error';

export function RegisterPage() {
  useDocumentTitle('register.title');

  const [email, setEmail] = useState('');
  const [status, setStatus] = useState<SubmitStatus>('idle');

  async function handleSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setStatus('submitting');
    try {
      await client.post('/users', { email });
      setStatus('done');
    } catch {
      setStatus('error');
    }
  }

  return (
    <form onSubmit={handleSubmit} aria-label="register">
      <h1>Crear cuenta</h1>

      {status === 'done' && <p role="status">Revisá tu email para continuar con el registro.</p>}
      {status === 'error' && <p role="alert">No pudimos crear la cuenta. Intentá de nuevo.</p>}

      <label htmlFor="register-email">Email</label>
      <input
        id="register-email"
        type="email"
        name="email"
        autoComplete="email"
        value={email}
        onChange={(event) => setEmail(event.target.value)}
        required
      />

      <button type="submit" disabled={status === 'submitting'}>
        Registrarme
      </button>
    </form>
  );
}
