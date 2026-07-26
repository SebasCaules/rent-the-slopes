// ShareLinkModal — adaptado desde `.design-sync/rts-react/src/components/ShareLinkModal.tsx`
// (`_ANEXO-reconciliacion-port.md §3`, ola 1). Markup/clases 1:1 con el port (equivalente a
// `share-link-modal.tag`, montado hoy desde `products/detail.jsp`).
//
// Delta de adaptación aplicado (ADAPTACIÓN §2 de la tarea, no D-a estricto): el port no exponía
// NINGÚN texto como prop (constantes de módulo hardcodeadas en español). Acá se convierten en
// props opcionales con el mismo default en español como fallback — las pantallas pasan `t('...')`
// cuando quieran otro idioma (mismas keys que el JSP real: `product.share.modal.title`,
// `.subtitle`, `product.share.copyBtn`, `product.share.via`, `.whatsapp.aria`, `.facebook.aria`,
// `confirm.close`).
//
// `shareUrl` sigue siendo un string absoluto de link público (WhatsApp/Facebook/input) — NO se
// convierte a `<Link>` de react-router, no es una ruta interna (D-b, anexo §3 fila ShareLinkModal).
//
// Copy: reemplaza el `navigator.clipboard` directo del port (sin fallback, se rompería en el
// deploy HTTP de la cátedra) por `copyToClipboard` de `lib/clipboard.ts` — HTTP-safe, mismo
// patrón que `window.pawCopyToClipboard` del JSP real (`docs/views-and-jsp.md`).
//
// Migrado al shell compartido `Modal` (`variant="feedback"`, DS-04/DS-05,
// `0_Plans/audits/design-system/TODO_design-system.md`) — gana Escape + click-afuera (este modal
// no tenía ninguno de los dos) y el scroll-lock/focus-trap. Tres deltas de paridad visual quedan
// documentados (no cubiertos por el contrato de `Modal`, reportados en el handoff de esta tarea
// en vez de forzados):
// 1. El badge de ícono pasa de 56px (`.share-modal__icon`, override de especificidad en
//    `modals.css:190`) al tamaño default de `feedback-modal__icon` (72px) — `ModalIcon` no expone
//    una clase extra para el wrapper del ícono.
// 2. El subtítulo, que en el shell viejo vivía pegado al título dentro del mismo bloque
//    `pt-4 pb-0` (separación mínima, `mb-1`/`mb-0`), ahora es el primer `children` dentro del
//    bloque de body de `Modal` (`pt-3 pb-2`) — la separación título↔subtítulo crece levemente.
// 3. El padding inferior del bloque de contenido pasa de `pb-4` (1.5rem) a `pb-2` (0.5rem) de
//    `Modal` más `pb-3` (1rem) agregado acá vía `bodyClassName` — la suma da el mismo 1.5rem
//    total, así que no hay delta visual real en este punto.
//
// Fix post-migración: el bloque de contenido del port viejo (`px-4 pt-3 pb-4`, sin `text-center`)
// no centraba su texto; el body wrapper de `Modal` (variant `feedback`) sí trae `text-center`
// ambiente. El label/fila social ya fijaban su propia alineación (`share-modal__social-label`
// con `text-align: center` explícito, `share-modal__social-row` como flex), pero
// `share-modal__url-input` no tenía `text-align` propio y heredaba el centrado ambiente,
// centrando el valor del link en vez de dejarlo a la izquierda. Fijado con
// `text-align: left` en `share-modal__url-input` (`modals.css`), sin tocar el markup.
import { useEffect, useRef, useState } from 'react';
import { copyToClipboard } from '../lib/clipboard';
import { Modal } from './Modal';

const COPIED_FEEDBACK_MS = 1500;

export interface ShareLinkModalProps {
  /** Controls visibility; when false the modal renders nothing. */
  open: boolean;
  /** Called by the corner X. */
  onClose?: () => void;
  /** Absolute URL being shared — fills the readonly input and the social links. */
  shareUrl: string;
  /** Called after a successful copy (the copy itself is HTTP-safe, via `copyToClipboard`). */
  onCopy?: () => void;
  /** Modal title / input aria-label; default "Compartir publicación". */
  title?: string;
  /** Modal subtitle; default "Copiá este link para compartirlo con quien quieras.". */
  subtitle?: string;
  /** Copy button aria-label; default "Copiar link". */
  copyLabel?: string;
  /** Label above the social-share pills; default "o compartir en". */
  shareViaLabel?: string;
  /** WhatsApp pill aria-label; default "Compartir en WhatsApp". */
  whatsappAria?: string;
  /** Facebook pill aria-label; default "Compartir en Facebook". */
  facebookAria?: string;
  /** Corner close-button aria-label; default "Cerrar". */
  closeLabel?: string;
}

/** Share modal: readonly URL input with a copy button (brief green "copied" state) plus WhatsApp/Facebook share pills. */
export function ShareLinkModal({
  open,
  onClose,
  shareUrl,
  onCopy,
  title = 'Compartir publicación',
  subtitle = 'Copiá este link para compartirlo con quien quieras.',
  copyLabel = 'Copiar link',
  shareViaLabel = 'o compartir en',
  whatsappAria = 'Compartir en WhatsApp',
  facebookAria = 'Compartir en Facebook',
  closeLabel = 'Cerrar',
}: ShareLinkModalProps) {
  const [copied, setCopied] = useState(false);
  const timerRef = useRef<number | null>(null);

  useEffect(() => {
    if (!open) {
      if (timerRef.current !== null) {
        window.clearTimeout(timerRef.current);
        timerRef.current = null;
      }
      setCopied(false);
    }
    return () => {
      if (timerRef.current !== null) {
        window.clearTimeout(timerRef.current);
        timerRef.current = null;
      }
    };
  }, [open]);

  const handleClose = onClose ?? (() => {});

  const encoded = encodeURIComponent(shareUrl);
  const whatsappHref = `https://wa.me/?text=${encoded}`;
  const facebookHref = `https://www.facebook.com/sharer/sharer.php?u=${encoded}`;

  const handleCopy = async () => {
    const succeeded = await copyToClipboard(shareUrl);
    if (!succeeded) {
      return;
    }
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
    }
    setCopied(true);
    timerRef.current = window.setTimeout(() => {
      setCopied(false);
      timerRef.current = null;
    }, COPIED_FEEDBACK_MS);
    onCopy?.();
  };

  return (
    <Modal
      open={open}
      onClose={handleClose}
      variant="feedback"
      icon={{ className: 'bi bi-share-fill', tone: 'success' }}
      title={title}
      titleClassName="mb-1"
      closeLabel={closeLabel}
      bodyClassName="pb-3"
    >
      <p className="mb-3">{subtitle}</p>

      <div className="share-modal__url-group">
        <input type="text" className="share-modal__url-input" value={shareUrl} readOnly aria-label={title} />
        <button
          type="button"
          className={
            copied
              ? 'btn btn-custom btn-sm-custom share-modal__copy-btn share-modal__copy-btn--copied'
              : 'btn btn-custom btn-sm-custom share-modal__copy-btn'
          }
          aria-label={copyLabel}
          onClick={handleCopy}
        >
          <i
            className={copied ? 'bi bi-check2' : 'bi bi-copy'}
            style={copied ? { color: 'var(--color-success)' } : undefined}
            aria-hidden="true"
          />
        </button>
      </div>

      <p className="share-modal__social-label">{shareViaLabel}</p>
      <div className="share-modal__social-row">
        <a
          href={whatsappHref}
          target="_blank"
          rel="noopener noreferrer"
          className="share-modal__social-pill share-modal__social-pill--whatsapp"
          aria-label={whatsappAria}
        >
          <i className="bi bi-whatsapp" aria-hidden="true" />
          <span>WhatsApp</span>
        </a>
        <a
          href={facebookHref}
          target="_blank"
          rel="noopener noreferrer"
          className="share-modal__social-pill share-modal__social-pill--facebook"
          aria-label={facebookAria}
        >
          <i className="bi bi-facebook" aria-hidden="true" />
          <span>Facebook</span>
        </a>
      </div>
    </Modal>
  );
}
