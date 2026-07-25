import { useEffect, useState } from 'react';
import { cx } from '../lib/cx';
import { ImageGallery } from './ImageGallery';

export interface ImageCarouselProps {
  imageUrls: string[];
  /** When true the main image navigates to `href` instead of opening the lightbox (which is omitted). */
  noLightbox?: boolean;
  /** Destination when `noLightbox` is set and the main image is clicked. */
  href?: string;
  /** Main image alt; default = i18n `carousel.mainAlt`. */
  mainAlt?: string;
  /** Lightbox image alt; default = i18n `carousel.expandedAlt`. */
  expandedAlt?: string;
  /** Prev-arrow aria-label; default = i18n `carousel.prev`. */
  prevLabel?: string;
  /** Next-arrow aria-label; default = i18n `carousel.next`. */
  nextLabel?: string;
  /** Lightbox close aria-label; default = i18n `carousel.close`. */
  closeLabel?: string;
}

/** Main-image carousel with prev/next arrows, thumbnail strip and a full-screen lightbox (Escape / arrow keys / overlay click). */
export function ImageCarousel({
  imageUrls,
  noLightbox,
  href,
  mainAlt = 'Imagen principal',
  expandedAlt = 'Imagen ampliada',
  prevLabel = 'Anterior',
  nextLabel = 'Siguiente',
  closeLabel = 'Cerrar',
}: ImageCarouselProps) {
  const [activeIndex, setActiveIndex] = useState(0);
  const [lightboxOpen, setLightboxOpen] = useState(false);
  const count = imageUrls.length;

  const showPrev = () => setActiveIndex((i) => (count === 0 ? 0 : (i - 1 + count) % count));
  const showNext = () => setActiveIndex((i) => (count === 0 ? 0 : (i + 1) % count));

  const openLightbox = () => setLightboxOpen(true);
  const closeLightbox = () => setLightboxOpen(false);

  // The JSP locked body scroll and bound Escape/ArrowLeft/ArrowRight while the lightbox was visible.
  useEffect(() => {
    if (!lightboxOpen) {
      return;
    }
    document.body.style.overflow = 'hidden';
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setLightboxOpen(false);
      } else if (e.key === 'ArrowLeft') {
        setActiveIndex((i) => (count === 0 ? 0 : (i - 1 + count) % count));
      } else if (e.key === 'ArrowRight') {
        setActiveIndex((i) => (count === 0 ? 0 : (i + 1) % count));
      }
    };
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.body.style.overflow = '';
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [lightboxOpen, count]);

  const onMainClick = () => {
    if (noLightbox) {
      if (href) {
        window.location.href = href;
      }
    } else {
      openLightbox();
    }
  };

  return (
    <>
      <div className="image-carousel">
        {/* Main large image */}
        <div className="image-carousel__main">
          {count > 0 && (
            <>
              {count > 1 && (
                <button
                  className="image-carousel__arrow image-carousel__arrow--prev"
                  onClick={(e) => {
                    e.stopPropagation();
                    showPrev();
                  }}
                  aria-label={prevLabel}
                >
                  <i className="bi bi-chevron-left" />
                </button>
              )}
              <img
                src={imageUrls[activeIndex]}
                alt={mainAlt}
                className="image-carousel__main-img--clickable"
                onClick={onMainClick}
              />
              {count > 1 && (
                <button
                  className="image-carousel__arrow image-carousel__arrow--next"
                  onClick={(e) => {
                    e.stopPropagation();
                    showNext();
                  }}
                  aria-label={nextLabel}
                >
                  <i className="bi bi-chevron-right" />
                </button>
              )}
            </>
          )}
        </div>

        {/* Thumbnails */}
        <ImageGallery imageUrls={imageUrls} activeIndex={activeIndex} onSelect={setActiveIndex} />
      </div>

      {/* Lightbox overlay (omitted when noLightbox) */}
      {!noLightbox && (
        <div
          className={cx('lightbox-overlay', lightboxOpen && 'lightbox-overlay--visible')}
          onClick={closeLightbox}
        >
          <button className="lightbox__close" onClick={closeLightbox} aria-label={closeLabel}>
            &times;
          </button>
          {count > 1 && (
            <button
              className="lightbox__arrow lightbox__arrow--prev"
              onClick={(e) => {
                e.stopPropagation();
                showPrev();
              }}
              aria-label={prevLabel}
            >
              <i className="bi bi-chevron-left" />
            </button>
          )}
          <img
            className="lightbox__img"
            src={count > 0 ? imageUrls[activeIndex] : ''}
            alt={expandedAlt}
            onClick={(e) => e.stopPropagation()}
          />
          {count > 1 && (
            <button
              className="lightbox__arrow lightbox__arrow--next"
              onClick={(e) => {
                e.stopPropagation();
                showNext();
              }}
              aria-label={nextLabel}
            >
              <i className="bi bi-chevron-right" />
            </button>
          )}
        </div>
      )}
    </>
  );
}
