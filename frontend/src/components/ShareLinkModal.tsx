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
import { useEffect, useId, useRef, useState } from 'react';
import { copyToClipboard } from '../lib/clipboard';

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
  const labelId = useId();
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

  if (!open) {
    return null;
  }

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
    <>
      <div
        className="modal fade show d-block"
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-labelledby={labelId}
      >
        <div className="modal-dialog modal-dialog-centered">
          <div className="modal-content border-0 shadow-lg rounded-4 position-relative">
            <button
              type="button"
              className="btn-close position-absolute modal-close-corner"
              aria-label={closeLabel}
              onClick={onClose}
            />

            <div className="px-4 pt-4 pb-0 text-center">
              <div className="share-modal__icon feedback-modal__icon feedback-modal__icon--success mb-3">
                <i className="bi bi-share-fill feedback-modal__icon-glyph" />
              </div>
              <h5 className="feedback-modal__title mb-1" id={labelId}>
                {title}
              </h5>
              <p className="feedback-modal__body mb-0">{subtitle}</p>
            </div>

            <div className="px-4 pt-3 pb-4">
              <div className="share-modal__url-group">
                <input
                  type="text"
                  className="share-modal__url-input"
                  value={shareUrl}
                  readOnly
                  aria-label={title}
                />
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
            </div>
          </div>
        </div>
      </div>
      <div className="modal-backdrop fade show" />
    </>
  );
}
