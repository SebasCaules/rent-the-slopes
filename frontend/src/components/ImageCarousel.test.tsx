// Tests de comportamiento para ImageCarousel: navegación prev/next circular, apertura/cierre del
// lightbox (delegado a Lightbox), navegación `to`/`href` en modo noLightbox, y aislamiento de
// estado entre instancias montadas en simultáneo (D-h/A-10).
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { ImageCarousel } from './ImageCarousel';

afterEach(() => {
  cleanup();
  document.body.style.overflow = '';
});

/** Stubs `window.location` for one test so `href` assignment can be asserted without real navigation. */
function stubWindowLocation() {
  const original = window.location;
  const stub = { href: '' } as unknown as Location;
  Object.defineProperty(window, 'location', { configurable: true, value: stub });
  return {
    get href() {
      return window.location.href;
    },
    restore() {
      Object.defineProperty(window, 'location', { configurable: true, value: original });
    },
  };
}

describe('ImageCarousel — navigation', () => {
  const imageUrls = ['/images/1', '/images/2', '/images/3'];

  it('shows the first image initially', () => {
    render(<ImageCarousel imageUrls={imageUrls} />);

    expect(screen.getByAltText('Imagen principal')).toHaveAttribute('src', '/images/1');
  });

  it('next/prev arrows advance and wrap around circularly', () => {
    const { container } = render(
      <ImageCarousel imageUrls={imageUrls} nextLabel="Siguiente" prevLabel="Anterior" />,
    );

    // Scoped to `.image-carousel__arrow--*` (not `getByRole` by label): the always-mounted
    // Lightbox also renders `lightbox__arrow--*` buttons with the same aria-label, so the label
    // alone is ambiguous — the class distinguishes the carousel's own arrows from the lightbox's.
    const main = () => screen.getByAltText('Imagen principal');
    const next = () => container.querySelector('.image-carousel__arrow--next') as HTMLElement;
    const prev = () => container.querySelector('.image-carousel__arrow--prev') as HTMLElement;

    expect(main()).toHaveAttribute('src', '/images/1');

    fireEvent.click(next());
    expect(main()).toHaveAttribute('src', '/images/2');

    fireEvent.click(next());
    expect(main()).toHaveAttribute('src', '/images/3');

    // wraps forward past the last image back to the first
    fireEvent.click(next());
    expect(main()).toHaveAttribute('src', '/images/1');

    // wraps backward past the first image to the last
    fireEvent.click(prev());
    expect(main()).toHaveAttribute('src', '/images/3');
  });

  it('does not render prev/next arrows for a single image', () => {
    render(<ImageCarousel imageUrls={['/images/1']} nextLabel="Siguiente" prevLabel="Anterior" />);

    expect(screen.queryByRole('button', { name: 'Siguiente' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Anterior' })).toBeNull();
  });

  it('renders no main image and no arrows for an empty image list', () => {
    const { container } = render(<ImageCarousel imageUrls={[]} />);

    expect(screen.queryByAltText('Imagen principal')).toBeNull();
    expect(container.querySelectorAll('.image-carousel__arrow')).toHaveLength(0);
  });

  it('clicking a thumbnail selects that image as the main one', () => {
    render(<ImageCarousel imageUrls={imageUrls} />);

    const thumbs = document.querySelectorAll('.image-gallery__thumb');
    fireEvent.click(thumbs[2]);

    expect(screen.getByAltText('Imagen principal')).toHaveAttribute('src', '/images/3');
  });
});

describe('ImageCarousel — lightbox', () => {
  const imageUrls = ['/images/1', '/images/2'];

  it('clicking the main image opens the lightbox showing the active image', () => {
    const { container } = render(<ImageCarousel imageUrls={imageUrls} expandedAlt="Imagen ampliada" />);

    expect(container.querySelector('.lightbox-overlay--visible')).toBeNull();

    fireEvent.click(screen.getByAltText('Imagen principal'));

    expect(container.querySelector('.lightbox-overlay--visible')).not.toBeNull();
    expect(screen.getByAltText('Imagen ampliada')).toHaveAttribute('src', '/images/1');
  });

  it('Escape closes the lightbox', () => {
    const { container } = render(<ImageCarousel imageUrls={imageUrls} />);

    fireEvent.click(screen.getByAltText('Imagen principal'));
    expect(container.querySelector('.lightbox-overlay--visible')).not.toBeNull();

    fireEvent.keyDown(document, { key: 'Escape' });

    expect(container.querySelector('.lightbox-overlay--visible')).toBeNull();
  });

  it('the lightbox close button closes it', () => {
    const { container } = render(<ImageCarousel imageUrls={imageUrls} closeLabel="Cerrar" />);

    fireEvent.click(screen.getByAltText('Imagen principal'));
    fireEvent.click(screen.getByRole('button', { name: 'Cerrar' }));

    expect(container.querySelector('.lightbox-overlay--visible')).toBeNull();
  });

  it('does not render a lightbox at all when noLightbox is set', () => {
    const { container } = render(<ImageCarousel imageUrls={imageUrls} noLightbox href="/x" />);

    expect(container.querySelector('.lightbox-overlay')).toBeNull();
  });
});

describe('ImageCarousel — noLightbox navigation', () => {
  it('clicking the main image with `href` (no `to`) sets window.location.href', () => {
    const location = stubWindowLocation();
    render(<ImageCarousel imageUrls={['/images/1']} noLightbox href="/products/5" />);

    fireEvent.click(screen.getByAltText('Imagen principal'));

    expect(location.href).toBe('/products/5');
    location.restore();
  });

  it('clicking the main image with `to` navigates via client-side routing (no Router needed elsewhere)', () => {
    render(
      <MemoryRouter initialEntries={['/from']}>
        <Routes>
          <Route
            path="/from"
            element={<ImageCarousel imageUrls={['/images/1']} noLightbox to="/products/5" />}
          />
          <Route path="/products/5" element={<div data-testid="product-page">Producto</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByAltText('Imagen principal'));

    expect(screen.getByTestId('product-page')).toBeInTheDocument();
  });

  it('prefers `to` over `href` when both are set', () => {
    render(
      <MemoryRouter initialEntries={['/from']}>
        <Routes>
          <Route
            path="/from"
            element={
              <ImageCarousel
                imageUrls={['/images/1']}
                noLightbox
                to="/internal"
                href="https://external.example.com"
              />
            }
          />
          <Route path="/internal" element={<div data-testid="internal-page">Interno</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByAltText('Imagen principal'));

    expect(screen.getByTestId('internal-page')).toBeInTheDocument();
  });

  it('does nothing when noLightbox is set but neither `to` nor `href` is given', () => {
    const location = stubWindowLocation();
    render(<ImageCarousel imageUrls={['/images/1']} noLightbox />);

    expect(() => fireEvent.click(screen.getByAltText('Imagen principal'))).not.toThrow();
    expect(location.href).toBe('');
    location.restore();
  });
});

describe('ImageCarousel — multiple instances mounted at once', () => {
  it('two carousels keep independent active-image state (D-h/A-10: no shared globals)', () => {
    render(
      <>
        <div data-testid="carousel-a">
          <ImageCarousel imageUrls={['/a/1', '/a/2']} nextLabel="Siguiente" />
        </div>
        <div data-testid="carousel-b">
          <ImageCarousel imageUrls={['/b/1', '/b/2']} nextLabel="Siguiente" />
        </div>
      </>,
    );

    const carouselA = screen.getByTestId('carousel-a');
    const carouselB = screen.getByTestId('carousel-b');

    // `.image-carousel__arrow--next` (not `getByRole` by label): carousel-a's own always-mounted
    // Lightbox also renders a same-labeled `lightbox__arrow--next` button in this subtree.
    const nextArrowA = carouselA.querySelector('.image-carousel__arrow--next') as HTMLElement;
    fireEvent.click(nextArrowA);

    expect(within(carouselA).getByAltText('Imagen principal')).toHaveAttribute('src', '/a/2');
    expect(within(carouselB).getByAltText('Imagen principal')).toHaveAttribute('src', '/b/1');
  });

  it('opening the lightbox on one carousel does not open the other', () => {
    const { container } = render(
      <>
        <div data-testid="carousel-a">
          <ImageCarousel imageUrls={['/a/1', '/a/2']} />
        </div>
        <div data-testid="carousel-b">
          <ImageCarousel imageUrls={['/b/1', '/b/2']} />
        </div>
      </>,
    );

    fireEvent.click(within(screen.getByTestId('carousel-a')).getByAltText('Imagen principal'));

    expect(container.querySelectorAll('.lightbox-overlay--visible')).toHaveLength(1);
  });
});
