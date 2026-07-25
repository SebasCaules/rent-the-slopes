import type { ReactNode } from 'react';
import { useId } from 'react';
import { useTranslation } from 'react-i18next';
import { cx } from '../lib/cx';

export type FeedbackModalIconTone = 'success' | 'danger';

export interface FeedbackModalProps {
  /** Controls visibility; when false the modal renders nothing. */
  open: boolean;
  /** Called by the corner X (when shown) and the single CTA button. */
  onClose?: () => void;
  /** Icon glyph classes (e.g. "bi bi-check-circle-fill"). */
  iconClass: string;
  /** Tints the icon circle and glyph; default success. */
  iconTone?: FeedbackModalIconTone;
  title: string;
  /** Plain string in most callers; accepts ReactNode so a caller can embed e.g. a copy-chip (same precedent as `ConfirmModal.body`). */
  body: ReactNode;
  /** Label of the single dismiss button. */
  ctaText: string;
  /** When true the corner X is hidden — the user must acknowledge via the CTA. */
  staticBackdrop?: boolean;
}

/** Informative one-button result modal: tinted icon circle, title, body and a single CTA that dismisses it. */
export function FeedbackModal({
  open,
  onClose,
  iconClass,
  iconTone = 'success',
  title,
  body,
  ctaText,
  staticBackdrop = false,
}: FeedbackModalProps) {
  const labelId = useId();
  const { t: tCommon } = useTranslation('common');

  if (!open) {
    return null;
  }

  const iconBgClass = cx(
    'feedback-modal__icon',
    iconTone === 'danger' ? 'feedback-modal__icon--danger' : 'feedback-modal__icon--success',
    'mb-3',
  );
  const iconGlyphClass = cx(
    iconClass,
    'feedback-modal__icon-glyph',
    iconTone === 'danger' && 'feedback-modal__icon-glyph--danger',
  );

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
            {!staticBackdrop && (
              <button
                type="button"
                className="btn-close position-absolute modal-close-corner"
                aria-label={tCommon('common.close')}
                onClick={onClose}
              />
            )}

            <div className="px-4 pt-4 pb-0 text-center">
              <div className={iconBgClass}>
                <i className={iconGlyphClass} />
              </div>
              <h5 className="feedback-modal__title mb-0" id={labelId}>
                {title}
              </h5>
            </div>

            <div className="px-4 pt-3 pb-2 text-center">
              {/* `<div>`, not `<p>`: `body` now accepts ReactNode (a caller may embed block-level
                  content, e.g. a copy-chip `<div>` under the message — invalid nested inside a `<p>`). */}
              <div className="feedback-modal__body mb-0">{body}</div>
            </div>

            <div className="d-flex justify-content-center px-4 pb-4 pt-2">
              <button
                type="button"
                className="btn btn-custom btn-primary-custom btn-md-custom px-4"
                onClick={onClose}
              >
                {ctaText}
              </button>
            </div>
          </div>
        </div>
      </div>
      <div className="modal-backdrop fade show" />
    </>
  );
}
