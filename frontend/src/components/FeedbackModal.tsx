import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { Modal } from './Modal';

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
  /**
   * When true the corner X is hidden and the user must acknowledge via the CTA. As of DS-04 this
   * also disables Escape and click-outside dismissal (`dismissible={false}`) — the legacy
   * `feedback-modal.tag`'s `data-bs-backdrop="static" data-bs-keyboard="false"` did both, not just
   * hide the X.
   */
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
  const { t: tCommon } = useTranslation('common');
  const closeLabel = tCommon('common.close');
  const handleClose = onClose ?? (() => {});

  return (
    <Modal
      open={open}
      onClose={handleClose}
      dismissible={!staticBackdrop}
      variant="feedback"
      icon={{ className: iconClass, tone: iconTone }}
      title={title}
      closeLabel={closeLabel}
      showCloseButton={!staticBackdrop}
      titleClassName="mb-0"
      bodyClassName="mb-0"
      footer={
        <button
          type="button"
          className="btn btn-custom btn-primary-custom btn-md-custom px-4"
          onClick={handleClose}
        >
          {ctaText}
        </button>
      }
    >
      {body}
    </Modal>
  );
}
