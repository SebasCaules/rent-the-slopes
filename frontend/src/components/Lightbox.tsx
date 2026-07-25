// Lightbox — new shared component (FX-20, `_ANEXO-reconciliacion-port.md §5(c)`): the port had
// the lightbox overlay markup inlined inside ImageCarousel only. The design calls for ONE
// reusable lightbox shared by the image carousel (`gallery` mode: a navigable set with
// prev/next) and single-photo viewers such as review photo grids (`single` mode: one image, no
// navigation) — so the overlay is extracted here; ImageCarousel composes it instead of owning
// its own copy. Escape always closes; ArrowLeft/ArrowRight also navigate in `gallery` mode when
// there is more than one image. Body scroll is locked while open (same as the JSP's
// `openLightbox`/`closeLightbox`). State lives per mounted instance (`useId` for the root id) —
// no globals, no `document.getElementById`: the JSP's fixed `carousel-lightbox`/
// `carousel-lightbox-img` ids broke as soon as more than one carousel/lightbox existed on the
// same page (D-h, A-10 — do not regress to fixed ids).
import { useEffect, useId } from 'react';
import { cx } from '../lib/cx';

interface LightboxCommonProps {
  /** Whether the overlay is visible (toggles the `--visible` modifier / `display:flex`). */
  open: boolean;
  onClose: () => void;
  /** Close-button aria-label; default = i18n `carousel.close`. */
  closeLabel?: string;
  /** Image alt text. */
  alt?: string;
}

export interface LightboxSingleProps extends LightboxCommonProps {
  mode: 'single';
  imageUrl: string;
}

export interface LightboxGalleryProps extends LightboxCommonProps {
  mode: 'gallery';
  imageUrls: string[];
  activeIndex: number;
  onPrev: () => void;
  onNext: () => void;
  /** Prev-arrow aria-label; default = i18n `carousel.prev`. */
  prevLabel?: string;
  /** Next-arrow aria-label; default = i18n `carousel.next`. */
  nextLabel?: string;
}

export type LightboxProps = LightboxSingleProps | LightboxGalleryProps;

/**
 * Full-screen image lightbox: close button, optional prev/next navigation (`gallery` mode with
 * more than one image), Escape-to-close, click-on-overlay-to-close (clicking the image itself
 * does not close it, same as the JSP's `event.stopPropagation()`).
 */
export function Lightbox(props: LightboxProps) {
  const instanceId = useId();
  const closeLabel = props.closeLabel ?? 'Cerrar';
  const alt = props.alt ?? '';

  // Per-instance: reads `props` (this render's closure) directly, so two mounted Lightboxes
  // never share a listener or a body-scroll flag with each other.
  useEffect(() => {
    if (!props.open) {
      return;
    }
    document.body.style.overflow = 'hidden';
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        props.onClose();
        return;
      }
      if (props.mode === 'gallery' && props.imageUrls.length > 1) {
        if (e.key === 'ArrowLeft') {
          props.onPrev();
        } else if (e.key === 'ArrowRight') {
          props.onNext();
        }
      }
    };
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.body.style.overflow = '';
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [props]);

  const imageUrl = props.mode === 'single' ? props.imageUrl : (props.imageUrls[props.activeIndex] ?? '');
  const showArrows = props.mode === 'gallery' && props.imageUrls.length > 1;

  return (
    <div
      id={`lightbox-${instanceId}`}
      className={cx('lightbox-overlay', props.open && 'lightbox-overlay--visible')}
      onClick={props.onClose}
    >
      <button className="lightbox__close" onClick={props.onClose} aria-label={closeLabel}>
        &times;
      </button>
      {showArrows && props.mode === 'gallery' && (
        <button
          className="lightbox__arrow lightbox__arrow--prev"
          onClick={(e) => {
            e.stopPropagation();
            props.onPrev();
          }}
          aria-label={props.prevLabel}
        >
          <i className="bi bi-chevron-left" />
        </button>
      )}
      <img className="lightbox__img" src={imageUrl} alt={alt} onClick={(e) => e.stopPropagation()} />
      {showArrows && props.mode === 'gallery' && (
        <button
          className="lightbox__arrow lightbox__arrow--next"
          onClick={(e) => {
            e.stopPropagation();
            props.onNext();
          }}
          aria-label={props.nextLabel}
        >
          <i className="bi bi-chevron-right" />
        </button>
      )}
    </div>
  );
}
