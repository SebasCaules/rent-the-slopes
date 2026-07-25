// ImageCarousel — port §3 (`ola 1`). Adaptado del port
// (`.design-sync/rts-react/src/components/ImageCarousel.tsx`) con dos deltas:
//
// - D-b (links, `_ANEXO-reconciliacion-port.md §2/§3`): the port's `href` (used only when
//   `noLightbox` is set, to navigate away from the main image instead of opening the lightbox)
//   gets a sibling `to` prop for internal app routes, rendered as a React Router `<Link>` — same
//   pattern as `Button`/`BackLink`. `href` stays for an external/legacy destination
//   (`window.location.href`, identical to the port) when `to` is not given. No `useNavigate`
//   here on purpose: `<Link>` is only rendered when `to` is actually used, so — like
//   `Button`/`BackLink` — a caller that never sets `to` does not need a Router context.
// - FX-20 (`_ANEXO-reconciliacion-port.md §5(c)`): the lightbox overlay markup that used to be
//   inlined here was extracted to the shared `Lightbox` component (`gallery` mode). This
//   component now only owns `activeIndex`/`lightboxOpen` state and composes `ImageGallery` +
//   `Lightbox`.
//
// State stays per instance (`useState`, D-h/A-10) — two mounted carousels never share state.
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { ImageGallery } from './ImageGallery';
import { Lightbox } from './Lightbox';

export interface ImageCarouselProps {
  imageUrls: string[];
  /** When true the main image navigates to `to`/`href` instead of opening the lightbox (which is omitted). */
  noLightbox?: boolean;
  /** Internal app route when `noLightbox` is set and the main image is clicked. Takes precedence over `href`. */
  to?: string;
  /** External (or legacy) destination when `noLightbox` is set and `to` is not provided. */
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
  to,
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

  const onMainImgClick = () => {
    if (noLightbox) {
      if (href) {
        window.location.href = href;
      }
      return;
    }
    openLightbox();
  };

  const mainImage =
    noLightbox && to ? (
      <Link to={to} className="image-carousel__main-img--clickable d-block w-100 h-100">
        <img src={imageUrls[activeIndex]} alt={mainAlt} />
      </Link>
    ) : (
      <img
        src={imageUrls[activeIndex]}
        alt={mainAlt}
        className="image-carousel__main-img--clickable"
        onClick={onMainImgClick}
      />
    );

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
              {mainImage}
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
        <Lightbox
          mode="gallery"
          open={lightboxOpen}
          onClose={closeLightbox}
          imageUrls={imageUrls}
          activeIndex={activeIndex}
          onPrev={showPrev}
          onNext={showNext}
          alt={expandedAlt}
          prevLabel={prevLabel}
          nextLabel={nextLabel}
          closeLabel={closeLabel}
        />
      )}
    </>
  );
}
