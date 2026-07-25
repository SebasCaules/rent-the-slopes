// ToastProvider — NUEVO, no está en el port (`_ANEXO-reconciliacion-port.md §4`, paso S-F1.0).
// Reemplaza el contenedor global `#rts-toast-container` de `footer.tag` + el dispatcher
// `window.showFlashToast` de `head.jsp` (fix FX-16): acá vive como contexto de React en vez
// de globals en `window`/`document.getElementById` (D-h — estado por instancia, sin globals).
// Markup/clases/timings 1:1 con `webapp/src/main/webapp/css/toast.css` + el dispatcher real:
//   - 4 tipos (success/info/error/warning), cada uno con su ícono Bootstrap (`bi-*`).
//   - Auto-dismiss a los 4500ms; salida animada vía `.rts-toast--out` y removido del DOM
//     280ms después (mismo timing que el `dismiss()` de `head.jsp`).
//   - Contenedor con `aria-live="polite"` `aria-atomic="false"` para lectores de pantalla.
// Texto por props (D-a, ADAPTACIÓN): el mensaje de cada toast lo pasa el caller vía `show()`;
// el único texto propio del componente es el aria-label del botón de cierre, con el default en
// español "Cerrar" (mismo valor que `confirm.close` en `messages.properties`) como fallback —
// las pantallas que necesiten otro idioma pasan `closeLabel={t('common.close')}`.
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react';
import { cx } from '../lib/cx';

export type ToastType = 'success' | 'info' | 'error' | 'warning';

export interface ToastContextValue {
  /** Enqueues a toast; auto-dismisses after 4500ms unless closed earlier. */
  show: (message: string, type?: ToastType) => void;
}

export interface ToastProviderProps {
  children: ReactNode;
  /** Aria-label for each toast's dismiss button; defaults to "Cerrar" (D-a fallback). */
  closeLabel?: string;
}

interface ToastItem {
  id: number;
  message: string;
  type: ToastType;
  exiting: boolean;
}

interface ToastTimers {
  auto: number | null;
  exit: number | null;
}

const DEFAULT_TYPE: ToastType = 'success';
const AUTO_DISMISS_MS = 4500;
const EXIT_ANIMATION_MS = 280;
const DEFAULT_CLOSE_LABEL = 'Cerrar';

const TOAST_ICONS: Record<ToastType, string> = {
  success: 'bi-check-circle-fill',
  info: 'bi-info-circle-fill',
  error: 'bi-x-circle-fill',
  warning: 'bi-exclamation-triangle-fill',
};

const ToastContext = createContext<ToastContextValue | null>(null);

/** Provides `useToast()` to descendants and renders the fixed `#rts-toast-container`. Mount once near the app root — not inside Footer. */
export function ToastProvider({ children, closeLabel = DEFAULT_CLOSE_LABEL }: ToastProviderProps) {
  const [toasts, setToasts] = useState<ToastItem[]>([]);
  const nextIdRef = useRef(0);
  const timersRef = useRef<Map<number, ToastTimers>>(new Map());

  const clearTimers = useCallback((id: number) => {
    const timers = timersRef.current.get(id);
    if (timers?.auto !== null && timers?.auto !== undefined) {
      window.clearTimeout(timers.auto);
    }
    if (timers?.exit !== null && timers?.exit !== undefined) {
      window.clearTimeout(timers.exit);
    }
    timersRef.current.delete(id);
  }, []);

  const remove = useCallback((id: number) => {
    setToasts((current) => current.filter((toast) => toast.id !== id));
    timersRef.current.delete(id);
  }, []);

  const dismiss = useCallback(
    (id: number) => {
      setToasts((current) =>
        current.map((toast) => (toast.id === id ? { ...toast, exiting: true } : toast)),
      );
      const existing = timersRef.current.get(id);
      if (existing?.auto !== null && existing?.auto !== undefined) {
        window.clearTimeout(existing.auto);
      }
      const exitTimer = window.setTimeout(() => remove(id), EXIT_ANIMATION_MS);
      timersRef.current.set(id, { auto: null, exit: exitTimer });
    },
    [remove],
  );

  const show = useCallback(
    (message: string, type: ToastType = DEFAULT_TYPE) => {
      const id = nextIdRef.current++;
      setToasts((current) => [...current, { id, message, type, exiting: false }]);
      const autoTimer = window.setTimeout(() => dismiss(id), AUTO_DISMISS_MS);
      timersRef.current.set(id, { auto: autoTimer, exit: null });
    },
    [dismiss],
  );

  useEffect(() => {
    const timers = timersRef.current;
    return () => {
      Array.from(timers.keys()).forEach((id) => clearTimers(id));
    };
  }, [clearTimers]);

  const value = useMemo<ToastContextValue>(() => ({ show }), [show]);

  return (
    <ToastContext.Provider value={value}>
      {children}
      <div id="rts-toast-container" aria-live="polite" aria-atomic="false">
        {toasts.map((toast) => (
          <div
            key={toast.id}
            className={cx('rts-toast', `rts-toast--${toast.type}`, toast.exiting && 'rts-toast--out')}
          >
            <i className={cx('bi', TOAST_ICONS[toast.type], 'rts-toast__icon')} aria-hidden="true" />
            <span className="rts-toast__msg">{toast.message}</span>
            <button
              type="button"
              className="rts-toast__close"
              aria-label={closeLabel}
              onClick={() => dismiss(toast.id)}
            >
              &times;
            </button>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  );
}

/** Reads the toast context; throws when rendered outside a `<ToastProvider>` (programmer error, fail fast). */
export function useToast(): ToastContextValue {
  const ctx = useContext(ToastContext);
  if (!ctx) {
    throw new Error('useToast must be used within a <ToastProvider>');
  }
  return ctx;
}
