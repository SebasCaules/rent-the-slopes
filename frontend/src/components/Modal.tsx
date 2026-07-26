// Modal — shared shell for the 16 `*Modal.tsx` components (DS-03/DS-04/DS-05,
// `0_Plans/audits/design-system/TODO_design-system.md`). Extracted from the 14 hand-rolled
// Bootstrap shells that had drifted apart on Escape/backdrop-close (DS-04) and focus/scroll-lock
// (DS-05). Covers the two variants the JSP legitimately had (`03-frontend-design-system.md`
// §4.8): `feedback` (tinted icon circle + centered title/body + centered footer — `confirm-modal`
// and `feedback-modal` tags) and `header` (`.modal-header`/`.modal-body`/`.modal-footer` —
// booking/admin/profile dialogs). No portal (mount stays inline, matching the pre-existing
// pattern already documented in `ConfirmModal`/`FeedbackModal`/`AdminReportsListModal`) — only
// behavior changes.
import type { KeyboardEvent, ReactNode } from 'react';
import { useEffect, useId, useRef } from 'react';
import { cx } from '../lib/cx';

export type ModalVariant = 'feedback' | 'header';
export type ModalIconTone = 'success' | 'danger';
export type ModalSize = 'md' | 'lg';

export interface ModalIcon {
  /** Full icon glyph classes (e.g. "bi bi-check-circle-fill"). */
  className: string;
  /** Tints the icon circle (and glyph when danger); default success. */
  tone?: ModalIconTone;
}

export interface ModalProps {
  /** Controls visibility; when false the modal renders nothing. */
  open: boolean;
  onClose: () => void;
  /**
   * Escape and click-outside-the-dialog dismiss the modal; default true. Set to `false` for the
   * 4 legacy `staticBackdrop`/`data-bs-backdrop="static"` sites (DS-04): `IdentityConflictModal`,
   * `PriceConflictModal`, `FeedbackModal` with `staticBackdrop`, and the `RentActionPanel` result
   * modal.
   */
  dismissible?: boolean;
  variant: ModalVariant;
  /** `lg` adds `modal-lg` to the dialog (e.g. `IdentityConflictModal`, `AdminReportsListModal`). */
  size?: ModalSize;
  /** Adds `modal-dialog-scrollable` (e.g. `AdminReportsListModal`'s report list). */
  scrollable?: boolean;
  /** `aria-labelledby` target + the title's `id`; defaults to an internally generated `useId()`. */
  labelledById?: string;
  /** Tinted icon circle — only rendered in the `feedback` variant. */
  icon?: ModalIcon;
  title?: ReactNode;
  /**
   * `header` variant only — replaces the default `<h5 class="modal-title">` block with custom
   * markup (e.g. `AdminReportsListModal`'s cover image + heading + subtitle). The close button is
   * still governed by `showCloseButton`. When using this, pass `labelledById` and put that id on
   * your own title element so the dialog keeps its accessible name.
   */
  header?: ReactNode;
  /** Hides the corner/header close button; default true. */
  showCloseButton?: boolean;
  /** `aria-label` of the close button — always i18n'd by the caller (no default: a hardcoded
   * fallback would be an untranslated user-visible string, `docs/correcciones-cohorte.md` §2.1). */
  closeLabel: string;
  children: ReactNode;
  footer?: ReactNode;
  /** Extra classes on the outermost `.modal` div (e.g. `report-modal`, `profile-modal`). */
  className?: string;
  /** Extra classes on `.modal-dialog`, in addition to `size`/`scrollable` (e.g. `report-modal__dialog`). */
  dialogClassName?: string;
  /**
   * Replaces the variant's base styling classes on `.modal-content` (default `feedback`:
   * `border-0 shadow-lg rounded-4 position-relative`; default `header`: none). `undefined` keeps
   * the variant default; pass `''` (or any other string) to override it. For modals whose own CSS
   * already owns the border/shadow (e.g. `report-modal`) — avoids fighting the `!important` that
   * ships on Bootstrap's `border-0`/`shadow-lg`/`rounded-4` utilities. `contentClassName` is still
   * applied on top, additively.
   */
  contentBaseClassName?: string;
  /** Extra classes on `.modal-content`, appended after the variant's base styling. */
  contentClassName?: string;
  /** `header` variant only — extra classes on `.modal-header` (e.g. `border-0 pb-0`). */
  headerClassName?: string;
  /** Extra classes on the footer wrapper, appended after the variant's base layout (e.g. `gap-2`
   * for a 2-button `feedback` footer, or `border-0` for a `header` footer). */
  footerClassName?: string;
  /** `feedback` variant only — extra classes on the `<h5>` title, appended after `feedback-modal__title`. */
  titleClassName?: string;
  /** Extra classes on the body wrapper: appended after `feedback-modal__body` (feedback variant)
   * or after `modal-body` (header variant — Bootstrap spacing utilities placed here override
   * `.modal-body`'s own padding, e.g. `px-4 pb-4 pt-0` to reproduce a legacy custom body). */
  bodyClassName?: string;
}

const FOCUSABLE_SELECTOR =
  'a[href], button:not([disabled]), textarea:not([disabled]), input:not([disabled]), select:not([disabled]), [tabindex]:not([tabindex="-1"])';

function getFocusableElements(container: HTMLElement | null): HTMLElement[] {
  if (!container) {
    return [];
  }
  return Array.from(container.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR));
}

/**
 * Shared modal shell: Escape + click-outside close (DS-04), body scroll-lock + focus-in/focus-trap
 * (DS-05), and the two footer/header layouts the design system defines (DS-03). `null` while
 * closed — same "no portal" contract every existing `*Modal.tsx` already relies on.
 */
export function Modal({
  open,
  onClose,
  dismissible = true,
  variant,
  size = 'md',
  scrollable = false,
  labelledById,
  icon,
  title,
  header,
  showCloseButton = true,
  closeLabel,
  children,
  footer,
  className,
  dialogClassName,
  contentBaseClassName,
  contentClassName,
  headerClassName,
  footerClassName,
  titleClassName,
  bodyClassName,
}: ModalProps) {
  const generatedId = useId();
  const titleId = labelledById ?? generatedId;
  const contentRef = useRef<HTMLDivElement>(null);
  const previouslyFocusedRef = useRef<HTMLElement | null>(null);
  const onCloseRef = useRef(onClose);
  onCloseRef.current = onClose;

  // Escape closes (DS-04) — mirrors the pattern already proven in `Lightbox.tsx`.
  useEffect(() => {
    if (!open || !dismissible) {
      return;
    }
    const onKeyDown = (e: globalThis.KeyboardEvent) => {
      if (e.key === 'Escape') {
        onCloseRef.current();
      }
    };
    document.addEventListener('keydown', onKeyDown);
    return () => document.removeEventListener('keydown', onKeyDown);
  }, [open, dismissible]);

  // Body scroll-lock while open (DS-05), cleanup restores the prior inline value.
  useEffect(() => {
    if (!open) {
      return;
    }
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => {
      document.body.style.overflow = previousOverflow;
    };
  }, [open]);

  // Focus-in on open + focus-restore on close (DS-05) — same shape as `LangToggle`'s
  // focus-back-to-trigger, generalized to "whatever had focus before the modal opened".
  useEffect(() => {
    if (!open) {
      return;
    }
    previouslyFocusedRef.current = document.activeElement as HTMLElement | null;
    const [first] = getFocusableElements(contentRef.current);
    (first ?? contentRef.current)?.focus();
    return () => {
      previouslyFocusedRef.current?.focus();
    };
  }, [open]);

  if (!open) {
    return null;
  }

  // Focus-trap (DS-05): Tab past the last focusable wraps to the first, Shift+Tab past the first
  // wraps to the last.
  function handleContentKeyDown(e: KeyboardEvent<HTMLDivElement>): void {
    if (e.key !== 'Tab') {
      return;
    }
    const focusables = getFocusableElements(contentRef.current);
    if (focusables.length === 0) {
      return;
    }
    const first = focusables[0];
    const last = focusables[focusables.length - 1];
    if (e.shiftKey && document.activeElement === first) {
      e.preventDefault();
      last.focus();
    } else if (!e.shiftKey && document.activeElement === last) {
      e.preventDefault();
      first.focus();
    }
  }

  // Click-outside-the-dialog close (DS-04). The backdrop is a sibling of `.modal`, not its
  // ancestor — and `.modal` (z-index above `.modal-backdrop`, see `colors.css`'s z-index ladder)
  // is what actually receives the click on the "backdrop" area in a real layout. Using
  // `target === currentTarget` on `.modal` itself (the real Bootstrap technique) is what makes
  // this fire for a genuine outside-click without needing `stopPropagation` on the dialog.
  function handleOverlayClick(e: React.MouseEvent<HTMLDivElement>): void {
    if (dismissible && e.target === e.currentTarget) {
      onClose();
    }
  }

  function handleBackdropClick(): void {
    if (dismissible) {
      onClose();
    }
  }

  const dialogClass = cx(
    'modal-dialog modal-dialog-centered',
    size === 'lg' && 'modal-lg',
    scrollable && 'modal-dialog-scrollable',
    dialogClassName,
  );

  const defaultContentBaseClassName =
    variant === 'feedback' ? 'border-0 shadow-lg rounded-4 position-relative' : '';
  const resolvedContentBaseClassName = contentBaseClassName ?? defaultContentBaseClassName;

  return (
    <>
      <div
        className={cx('modal fade show d-block', className)}
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        onClick={handleOverlayClick}
      >
        <div className={dialogClass}>
          <div
            ref={contentRef}
            className={cx('modal-content', resolvedContentBaseClassName, contentClassName)}
            onKeyDown={handleContentKeyDown}
            tabIndex={-1}
          >
            {variant === 'feedback' ? (
              <>
                {showCloseButton && (
                  <button
                    type="button"
                    className="btn-close position-absolute modal-close-corner"
                    aria-label={closeLabel}
                    onClick={onClose}
                  />
                )}

                <div className="px-4 pt-4 pb-0 text-center">
                  <div
                    className={cx(
                      'feedback-modal__icon',
                      'mb-3',
                      icon?.tone === 'danger'
                        ? 'feedback-modal__icon--danger'
                        : 'feedback-modal__icon--success',
                    )}
                  >
                    <i
                      className={cx(
                        icon?.className,
                        'feedback-modal__icon-glyph',
                        icon?.tone === 'danger' && 'feedback-modal__icon-glyph--danger',
                      )}
                    />
                  </div>
                  <h5 className={cx('feedback-modal__title', titleClassName)} id={titleId}>
                    {title}
                  </h5>
                </div>

                <div className="px-4 pt-3 pb-2 text-center">
                  <div className={cx('feedback-modal__body', bodyClassName)}>{children}</div>
                </div>

                {footer && (
                  <div className={cx('d-flex justify-content-center px-4 pb-4 pt-2', footerClassName)}>
                    {footer}
                  </div>
                )}
              </>
            ) : (
              <>
                <div className={cx('modal-header', headerClassName)}>
                  {header ?? (
                    <h5 className="modal-title" id={titleId}>
                      {title}
                    </h5>
                  )}
                  {showCloseButton && (
                    <button type="button" className="btn-close" aria-label={closeLabel} onClick={onClose} />
                  )}
                </div>

                <div className={cx('modal-body', bodyClassName)}>{children}</div>

                {footer && <div className={cx('modal-footer', footerClassName)}>{footer}</div>}
              </>
            )}
          </div>
        </div>
      </div>
      <div className="modal-backdrop fade show" onClick={handleBackdropClick} />
    </>
  );
}
