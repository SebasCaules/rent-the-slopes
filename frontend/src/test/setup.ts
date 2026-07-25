// Setup global de Vitest (declarado en `vite.config.ts` -> test.setupFiles).
// Arranca un server de MSW vacío por default: cada test agrega sus propios handlers
// vía `server.use(...)` y `resetHandlers()` los limpia entre tests.
import { afterAll, afterEach, beforeAll } from 'vitest';
import { setupServer } from 'msw/node';
import '@testing-library/jest-dom/vitest';

export const server = setupServer();

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());
