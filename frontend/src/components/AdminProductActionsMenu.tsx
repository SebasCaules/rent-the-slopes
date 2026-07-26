// AdminProductActionsMenu — S-F1.3 (`04 V1 §3`). Markup 1:1 con el bloque
// `product-detail__admin*` / `admin-status-badge*` de `products/detail.jsp` (clases exactas,
// solo el JS de hidden-forms + bootstrap.Modal se reemplaza por estado de React + `ConfirmModal`).
// Visible únicamente cuando el caller decide `hasRole('ADMIN') && !isOwner && !historical` — la
// autorización real la hace igual el backend en cada `PATCH`/`DELETE` (defensa en profundidad,
// `docs/security.md`). Pausar/eliminar van con `ConfirmModal` previo (nunca ejecutan directo);
// reanudar no lo necesita (mismo comportamiento que el JSP).
import { useEffect, useRef, useState } from 'react';
import { cx } from '../lib/cx';
import { ConfirmModal } from './ConfirmModal';

export type AdminProductStatus =
  | 'ACTIVE'
  | 'PAUSED'
  | 'DELETED'
  | 'PENDING_LOCATION'
  | 'UNDER_REVIEW'
  | 'PAUSED_NO_PICKUP_SPOT';

export interface AdminProductActionsMenuProps {
  status: AdminProductStatus;
  /** Resolved i18n label for the status badge (e.g. "Activo"). */
  statusLabel: string;
  /** Slug used for the CSS modifier (`admin-status-badge--<slug>`), e.g. "active". */
  statusModifier: string;
  triggerLabel: string;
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

/** Floating dropdown over the carousel: status badge + pause/resume/delete actions, each dangerous one gated by a `ConfirmModal`. */
export function AdminProductActionsMenu({
  status,
  statusLabel,
  statusModifier,
  triggerLabel,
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
}: AdminProductActionsMenuProps) {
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

  const isDeleted = status === 'DELETED';
  const isPaused = status === 'PAUSED' || status === 'PAUSED_NO_PICKUP_SPOT';

  return (
    <div className="dropdown product-detail__admin product-detail__admin--floating" ref={rootRef}>
      <button
        type="button"
        className="product-detail__admin-trigger"
        aria-expanded={menuOpen}
        aria-haspopup="menu"
        aria-label={triggerLabel}
        onClick={() => setMenuOpen((open) => !open)}
      >
        <i className="bi bi-shield-lock product-detail__admin-icon" aria-hidden="true" />
        <span className="product-detail__admin-label">{triggerLabel}</span>
        <span
          className={cx(
            'admin-status-badge',
            `admin-status-badge--${statusModifier}`,
            'product-detail__admin-status',
          )}
        >
          {statusLabel}
        </span>
        <i className="bi bi-caret-down-fill product-detail__admin-caret" aria-hidden="true" />
      </button>

      {!isDeleted ? (
        <ul
          className={cx('dropdown-menu product-detail__admin-menu', menuOpen && 'show')}
          data-bs-popper={menuOpen ? 'static' : undefined}
        >
          {isPaused ? (
            <li>
              <button
                type="button"
                className="dropdown-item product-detail__admin-action"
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
                className="dropdown-item product-detail__admin-action"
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
              className="dropdown-item product-detail__admin-action product-detail__admin-action--danger"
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
      ) : null}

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
