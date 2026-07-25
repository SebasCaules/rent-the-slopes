// Tests de comportamiento para Lightbox (FX-20): overlay compartido por ImageCarousel (modo
// `gallery`) y futuros visores de una sola imagen (modo `single`).
import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { Lightbox } from './Lightbox';

afterEach(() => {
  cleanup();
  document.body.style.overflow = '';
});

describe('Lightbox — single mode', () => {
  it('renders the given image with the given alt and no prev/next arrows', () => {
    render(
      <Lightbox mode="single" open imageUrl="/images/1" alt="Foto de la reseña" onClose={vi.fn()} />,
    );

    const img = screen.getByAltText('Foto de la reseña');
    expect(img).toHaveAttribute('src', '/images/1');
    expect(screen.queryByRole('button', { name: /Anterior|Siguiente/ })).toBeNull();
  });

  it('adds the --visible modifier only when open', () => {
    const { container, rerender } = render(
      <Lightbox mode="single" open={false} imageUrl="/images/1" onClose={vi.fn()} />,
    );

    expect(container.querySelector('.lightbox-overlay--visible')).toBeNull();

    rerender(<Lightbox mode="single" open imageUrl="/images/1" onClose={vi.fn()} />);

    expect(container.querySelector('.lightbox-overlay--visible')).not.toBeNull();
  });
});

describe('Lightbox — gallery mode', () => {
  const imageUrls = ['/images/1', '/images/2', '/images/3'];

  it('shows the image at activeIndex', () => {
    render(
      <Lightbox
        mode="gallery"
        open
        imageUrls={imageUrls}
        activeIndex={1}
        onPrev={vi.fn()}
        onNext={vi.fn()}
        onClose={vi.fn()}
        alt="Imagen ampliada"
      />,
    );

    expect(screen.getByAltText('Imagen ampliada')).toHaveAttribute('src', '/images/2');
  });

  it('hides prev/next arrows when there is only one image', () => {
    render(
      <Lightbox
        mode="gallery"
        open
        imageUrls={['/images/1']}
        activeIndex={0}
        onPrev={vi.fn()}
        onNext={vi.fn()}
        onClose={vi.fn()}
        prevLabel="Anterior"
        nextLabel="Siguiente"
      />,
    );

    expect(screen.queryByRole('button', { name: 'Anterior' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Siguiente' })).toBeNull();
  });

  it('shows prev/next arrows and calls onPrev/onNext when clicked, without closing', () => {
    const onPrev = vi.fn();
    const onNext = vi.fn();
    const onClose = vi.fn();
    render(
      <Lightbox
        mode="gallery"
        open
        imageUrls={imageUrls}
        activeIndex={0}
        onPrev={onPrev}
        onNext={onNext}
        onClose={onClose}
        prevLabel="Anterior"
        nextLabel="Siguiente"
      />,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Anterior' }));
    fireEvent.click(screen.getByRole('button', { name: 'Siguiente' }));

    expect(onPrev).toHaveBeenCalledTimes(1);
    expect(onNext).toHaveBeenCalledTimes(1);
    expect(onClose).not.toHaveBeenCalled();
  });

  it('ArrowLeft/ArrowRight navigate when open and more than one image', () => {
    const onPrev = vi.fn();
    const onNext = vi.fn();
    render(
      <Lightbox
        mode="gallery"
        open
        imageUrls={imageUrls}
        activeIndex={0}
        onPrev={onPrev}
        onNext={onNext}
        onClose={vi.fn()}
      />,
    );

    fireEvent.keyDown(document, { key: 'ArrowLeft' });
    fireEvent.keyDown(document, { key: 'ArrowRight' });
    fireEvent.keyDown(document, { key: 'ArrowRight' });

    expect(onPrev).toHaveBeenCalledTimes(1);
    expect(onNext).toHaveBeenCalledTimes(2);
  });

  it('does not navigate on ArrowLeft/ArrowRight when there is only one image', () => {
    const onPrev = vi.fn();
    const onNext = vi.fn();
    render(
      <Lightbox
        mode="gallery"
        open
        imageUrls={['/images/1']}
        activeIndex={0}
        onPrev={onPrev}
        onNext={onNext}
        onClose={vi.fn()}
      />,
    );

    fireEvent.keyDown(document, { key: 'ArrowLeft' });
    fireEvent.keyDown(document, { key: 'ArrowRight' });

    expect(onPrev).not.toHaveBeenCalled();
    expect(onNext).not.toHaveBeenCalled();
  });
});

describe('Lightbox — close behavior', () => {
  it('Escape closes the lightbox', () => {
    const onClose = vi.fn();
    render(<Lightbox mode="single" open imageUrl="/images/1" onClose={onClose} />);

    fireEvent.keyDown(document, { key: 'Escape' });

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('does not react to Escape when closed', () => {
    const onClose = vi.fn();
    render(<Lightbox mode="single" open={false} imageUrl="/images/1" onClose={onClose} />);

    fireEvent.keyDown(document, { key: 'Escape' });

    expect(onClose).not.toHaveBeenCalled();
  });

  it('clicking the image itself does not call onClose (stopPropagation)', () => {
    const onClose = vi.fn();
    render(<Lightbox mode="single" open imageUrl="/images/1" alt="Ampliada" onClose={onClose} />);

    fireEvent.click(screen.getByAltText('Ampliada'));

    expect(onClose).not.toHaveBeenCalled();
  });

  it('clicking the overlay background calls onClose', () => {
    const onClose = vi.fn();
    const { container } = render(
      <Lightbox mode="single" open imageUrl="/images/1" onClose={onClose} />,
    );

    fireEvent.click(container.querySelector('.lightbox-overlay') as HTMLElement);

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('the close button calls onClose (same as the port: the click also bubbles to the overlay, which is idempotent)', () => {
    const onClose = vi.fn();
    render(<Lightbox mode="single" open imageUrl="/images/1" closeLabel="Cerrar" onClose={onClose} />);

    fireEvent.click(screen.getByRole('button', { name: 'Cerrar' }));

    expect(onClose).toHaveBeenCalled();
  });

  it('locks body scroll while open and restores it on close/unmount', () => {
    const { rerender, unmount } = render(
      <Lightbox mode="single" open={false} imageUrl="/images/1" onClose={vi.fn()} />,
    );
    expect(document.body.style.overflow).toBe('');

    rerender(<Lightbox mode="single" open imageUrl="/images/1" onClose={vi.fn()} />);
    expect(document.body.style.overflow).toBe('hidden');

    rerender(<Lightbox mode="single" open={false} imageUrl="/images/1" onClose={vi.fn()} />);
    expect(document.body.style.overflow).toBe('');

    rerender(<Lightbox mode="single" open imageUrl="/images/1" onClose={vi.fn()} />);
    expect(document.body.style.overflow).toBe('hidden');

    unmount();
    expect(document.body.style.overflow).toBe('');
  });
});

describe('Lightbox — multiple instances mounted at once', () => {
  it('assigns each mounted instance a distinct root id', () => {
    const { container } = render(
      <>
        <Lightbox mode="single" open imageUrl="/images/a" onClose={vi.fn()} />
        <Lightbox mode="single" open imageUrl="/images/b" onClose={vi.fn()} />
      </>,
    );

    const overlays = container.querySelectorAll('.lightbox-overlay');
    expect(overlays).toHaveLength(2);
    const ids = Array.from(overlays).map((el) => el.id);
    expect(new Set(ids).size).toBe(2);
    expect(ids[0]).not.toBe('');
  });

  it('Escape on one open instance does not trigger the other instance close handler twice incorrectly — each fires its own onClose', () => {
    const onCloseA = vi.fn();
    const onCloseB = vi.fn();
    render(
      <>
        <Lightbox mode="single" open imageUrl="/images/a" onClose={onCloseA} />
        <Lightbox mode="single" open={false} imageUrl="/images/b" onClose={onCloseB} />
      </>,
    );

    fireEvent.keyDown(document, { key: 'Escape' });

    expect(onCloseA).toHaveBeenCalledTimes(1);
    expect(onCloseB).not.toHaveBeenCalled();
  });
});
