// Worker de MSW para el BROWSER de dev (demo sin backend): mismos handlers y
// fixtures que usan los tests de node. Se activa solo con localStorage
// 'rts-mock' = '1' en modo dev (ver main.tsx) — nunca llega al build de prod.
import { setupWorker } from 'msw/browser';
import { handlers } from './handlers';

export const worker = setupWorker(...handlers);
