// AdminProductStatusMenu — S-F3.1 (`/admin/products`, `04 V5 §2`, `05 §S-F3.1`).
//
// Table-row variant of the admin status pill: markup 1:1 with the
// `admin-status-badge`/`admin-status-dropdown`/`admin-status-menu*` classes of
// `admin/products.jsp` (NOT the same component as `AdminProductActionsMenu`, which
// is the floating trigger over the carousel on the product DETAIL page, S-F1.3 —
// same visual language, different DOM shape/classes, hence a separate component per
// the runbook). Three mutually-exclusive variants, in this priority order:
//   1. `DELETED` -> static pill, no menu (terminal state).
//   2. `UNDER_REVIEW` -> plain link to the product's report dashboard — resolving
//      the report is the only way out while under review, so no pause/delete here.
//   3. everything else -> dropdown: Resume (if paused) or Pause (with `ConfirmModal`),
//      always followed by Delete (with `ConfirmModal`).
// The Bootstrap `data-bs-toggle="dropdown"` JS wiring is replaced by local React
// state (`menuOpen`) + click-outside/Escape listeners — same pattern already used by
// `AdminProductActionsMenu`.
//
// `ConfirmModal` only exposes `iconTone: 'success' | 'danger'` (no "warning") — the
// JSP tinted the pause modal's icon warning-orange via inline JS. Both pause and
// delete use `iconTone="danger"` here, matching the choice already made by the
// sibling `AdminProductActionsMenu` (S-F1.3) rather than inventing an unsupported
// prop value.
import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { cx } from '../lib/cx';
import { ConfirmModal } from './ConfirmModal';

export interface AdminProductStatusMenuProps {
  /** Raw `ProductStatus` name (`ACTIVE`, `PAUSED`, `DELETED`, `UNDER_REVIEW`, ...). */
  status: string;
  /** Resolved i18n label for the status badge (e.g. "Activo"). */
  statusLabel: string;
  /** Slug used for the CSS modifier (`admin-status-badge--<slug>`), e.g. "active". */
  statusModifier: string;
  /** `title` of the dropdown trigger (variant 3). */
  actionsAriaLabel: string;
  /** `title` of the review link (variant 2). */
  reviewAriaLabel: string;
  /** `/admin/reports/by-product/{id}` — variant 2 target. */
  reviewHref: string;
  pauseLabel: string;
  resumeLabel: string;
  deleteLabel: string;
  pauseTitle: string;
  pauseBody: string;
  pauseConfirmText: string;
  pauseCancelText: string;
  deleteTitle: string;
  deleteBody: string;
  deleteConfirmText: string;
  deleteCancelText: string;
  onPause: () => void;
  onResume: () => void;
  onDelete: () => void;
}

/** Status pill that doubles as the actions trigger for one row of the admin products table. */
export function AdminProductStatusMenu({
  status,
  statusLabel,
  statusModifier,
  actionsAriaLabel,
  reviewAriaLabel,
  reviewHref,
  pauseLabel,
  resumeLabel,
  deleteLabel,
  pauseTitle,
  pauseBody,
  pauseConfirmText,
  pauseCancelText,
  deleteTitle,
  deleteBody,
  deleteConfirmText,
  deleteCancelText,
  onPause,
  onResume,
  onDelete,
}: AdminProductStatusMenuProps) {
  const [menuOpen, setMenuOpen] = useState(false);
  const [confirming, setConfirming] = useState<'pause' | 'delete' | null>(null);
  const rootRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!menuOpen) {
      return;
    }
    const onDocClick = (e: MouseEvent) => {
      if (rootRef.current && e.target instanceof Node && !rootRef.current.contains(e.target)) {
        setMenuOpen(false);
      }
    };
    const onKeydown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setMenuOpen(false);
      }
    };
    document.addEventListener('click', onDocClick);
    document.addEventListener('keydown', onKeydown);
    return () => {
      document.removeEventListener('click', onDocClick);
      document.removeEventListener('keydown', onKeydown);
    };
  }, [menuOpen]);

  const badgeClass = cx('admin-status-badge', `admin-status-badge--${statusModifier}`);

  if (status === 'DELETED') {
    return <span className={badgeClass}>{statusLabel}</span>;
  }

  if (status === 'UNDER_REVIEW') {
    return (
      <Link
        to={reviewHref}
        className={cx(badgeClass, 'admin-status-badge--interactive')}
        title={reviewAriaLabel}
        // The status cell is excluded from the row's own "navigate to detail" click
        // guard — stop propagation so this link's own navigation is the only effect.
        onClick={(e) => e.stopPropagation()}
      >
        {statusLabel}
        <i className="bi bi-chevron-right admin-status-badge__caret" aria-hidden="true" />
      </Link>
    );
  }

  // `Product.isPaused()` (`models/Product.java:168`) is `status == PAUSED` ONLY —
  // `PAUSED_NO_PICKUP_SPOT` is a distinct terminal-ish state with its own guard in
  // `ProductServiceImpl.updateStatus` (rejects `status=ACTIVE` while the provider has
  // zero active pickup spots, throwing `MissingPickupSpotException`/409). The legacy
  // JSP (`admin/products.jsp:376`, `p.paused`) therefore falls into the `c:otherwise`
  // branch for that status too, offering Pause (not Resume) — do NOT fold the two
  // statuses together here, it would offer a Resume action the backend rejects.
  const isPaused = status === 'PAUSED';

  return (
    <div className="dropdown admin-status-dropdown" ref={rootRef}>
      <button
        type="button"
        className={cx(badgeClass, 'admin-status-badge--interactive')}
        aria-expanded={menuOpen}
        aria-haspopup="menu"
        title={actionsAriaLabel}
        onClick={() => setMenuOpen((open) => !open)}
      >
        {statusLabel}
        <i className="bi bi-chevron-down admin-status-badge__caret" aria-hidden="true" />
      </button>

      <ul className={cx('dropdown-menu admin-status-menu', menuOpen && 'show')} data-bs-popper={menuOpen ? 'static' : undefined}>
        {isPaused ? (
          <li>
            <button
              type="button"
              className="dropdown-item admin-status-menu__item"
              onClick={() => {
                setMenuOpen(false);
                onResume();
              }}
            >
              <i className="bi bi-play-circle text-success" aria-hidden="true" />
              <span>{resumeLabel}</span>
            </button>
          </li>
        ) : (
          <li>
            <button
              type="button"
              className="dropdown-item admin-status-menu__item"
              onClick={() => {
                setMenuOpen(false);
                setConfirming('pause');
              }}
            >
              <i className="bi bi-pause-circle text-warning" aria-hidden="true" />
              <span>{pauseLabel}</span>
            </button>
          </li>
        )}
        <li>
          <hr className="dropdown-divider my-1" />
        </li>
        <li>
          <button
            type="button"
            className="dropdown-item admin-status-menu__item admin-status-menu__item--danger"
            onClick={() => {
              setMenuOpen(false);
              setConfirming('delete');
            }}
          >
            <i className="bi bi-trash" aria-hidden="true" />
            <span>{deleteLabel}</span>
          </button>
        </li>
      </ul>

      <ConfirmModal
        open={confirming === 'pause'}
        onClose={() => setConfirming(null)}
        onConfirm={() => {
          setConfirming(null);
          onPause();
        }}
        title={pauseTitle}
        body={pauseBody}
        confirmText={pauseConfirmText}
        cancelText={pauseCancelText}
        iconClass="bi bi-pause-circle"
        iconTone="danger"
        confirmVariant="danger"
      />
      <ConfirmModal
        open={confirming === 'delete'}
        onClose={() => setConfirming(null)}
        onConfirm={() => {
          setConfirming(null);
          onDelete();
        }}
        title={deleteTitle}
        body={deleteBody}
        confirmText={deleteConfirmText}
        cancelText={deleteCancelText}
        iconClass="bi bi-trash"
        iconTone="danger"
        confirmVariant="danger"
      />
    </div>
  );
}
