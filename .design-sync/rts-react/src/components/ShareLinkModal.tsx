import { useEffect, useId, useRef, useState } from 'react';

const TITLE = 'Compartir publicación';
const SUBTITLE = 'Copiá este link para compartirlo con quien quieras.';
const COPY_LABEL = 'Copiar link';
const SHARE_VIA_LABEL = 'o compartir en';
const WHATSAPP_ARIA = 'Compartir en WhatsApp';
const FACEBOOK_ARIA = 'Compartir en Facebook';
const CLOSE_LABEL = 'Cerrar';
const COPIED_FEEDBACK_MS = 1500;

export interface ShareLinkModalProps {
  /** Controls visibility; when false the modal renders nothing. */
  open: boolean;
  /** Called by the corner X. */
  onClose?: () => void;
  /** Absolute URL being shared — fills the readonly input and the social links. */
  shareUrl: string;
  /** Called after the copy button is pressed (the copy itself is best-effort in-component). */
  onCopy?: () => void;
}

/** Share modal: readonly URL input with a copy button (brief green "copied" state) plus WhatsApp/Facebook share pills. */
export function ShareLinkModal({ open, onClose, shareUrl, onCopy }: ShareLinkModalProps) {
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

  const handleCopy = () => {
    if (typeof navigator !== 'undefined' && navigator.clipboard) {
      navigator.clipboard.writeText(shareUrl).catch(() => {
        /* best effort — feedback still shown, host can copy via onCopy */
      });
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
              aria-label={CLOSE_LABEL}
              onClick={onClose}
            />

            <div className="px-4 pt-4 pb-0 text-center">
              <div className="share-modal__icon feedback-modal__icon feedback-modal__icon--success mb-3">
                <i className="bi bi-share-fill feedback-modal__icon-glyph" />
              </div>
              <h5 className="feedback-modal__title mb-1" id={labelId}>
                {TITLE}
              </h5>
              <p className="feedback-modal__body mb-0">{SUBTITLE}</p>
            </div>

            <div className="px-4 pt-3 pb-4">
              <div className="share-modal__url-group">
                <input
                  type="text"
                  className="share-modal__url-input"
                  value={shareUrl}
                  readOnly
                  aria-label={TITLE}
                />
                <button
                  type="button"
                  className={
                    copied
                      ? 'btn btn-custom btn-sm-custom share-modal__copy-btn share-modal__copy-btn--copied'
                      : 'btn btn-custom btn-sm-custom share-modal__copy-btn'
                  }
                  aria-label={COPY_LABEL}
                  onClick={handleCopy}
                >
                  <i
                    className={copied ? 'bi bi-check2' : 'bi bi-copy'}
                    style={copied ? { color: 'var(--color-success)' } : undefined}
                    aria-hidden="true"
                  />
                </button>
              </div>

              <p className="share-modal__social-label">{SHARE_VIA_LABEL}</p>
              <div className="share-modal__social-row">
                <a
                  href={whatsappHref}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="share-modal__social-pill share-modal__social-pill--whatsapp"
                  aria-label={WHATSAPP_ARIA}
                >
                  <i className="bi bi-whatsapp" aria-hidden="true" />
                  <span>WhatsApp</span>
                </a>
                <a
                  href={facebookHref}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="share-modal__social-pill share-modal__social-pill--facebook"
                  aria-label={FACEBOOK_ARIA}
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
