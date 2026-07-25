export interface ImageGalleryProps {
  imageUrls: string[];
  /** Index of the image currently shown by the parent carousel (marked with aria-current). */
  activeIndex?: number;
  /** Thumbnail click (the JSP called the carousel-scoped global `showImage(imageId)`). */
  onSelect?: (index: number) => void;
  /** Alt text builder per thumbnail, 1-based position; default = i18n `imageGallery.thumb.alt` ("Foto {0}"). */
  thumbAlt?: (position: number) => string;
}

/** Thumbnail strip of the image carousel; clicking a thumbnail selects that image. Not standalone — nested inside ImageCarousel. */
export function ImageGallery({
  imageUrls,
  activeIndex,
  onSelect,
  thumbAlt = (position) => `Foto ${position}`,
}: ImageGalleryProps) {
  return (
    <div className="image-gallery">
      {imageUrls.map((url, index) => (
        <div
          key={index}
          className="image-gallery__thumb"
          onClick={() => onSelect?.(index)}
          aria-current={activeIndex === index || undefined}
        >
          <img src={url} alt={thumbAlt(index + 1)} />
        </div>
      ))}
    </div>
  );
}
