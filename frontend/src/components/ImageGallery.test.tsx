// Tests de comportamiento para ImageGallery (thumbnail strip anidado dentro de ImageCarousel).
import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ImageGallery } from './ImageGallery';

afterEach(() => {
  cleanup();
});

describe('ImageGallery', () => {
  const imageUrls = ['/images/1', '/images/2', '/images/3'];

  it('renders one thumbnail per image with the default 1-based alt text', () => {
    render(<ImageGallery imageUrls={imageUrls} />);

    expect(screen.getByAltText('Foto 1')).toHaveAttribute('src', '/images/1');
    expect(screen.getByAltText('Foto 2')).toHaveAttribute('src', '/images/2');
    expect(screen.getByAltText('Foto 3')).toHaveAttribute('src', '/images/3');
  });

  it('renders no thumbnails for an empty list', () => {
    const { container } = render(<ImageGallery imageUrls={[]} />);

    expect(container.querySelectorAll('.image-gallery__thumb')).toHaveLength(0);
  });

  it('uses a custom thumbAlt builder when provided', () => {
    render(<ImageGallery imageUrls={imageUrls} thumbAlt={(position) => `Miniatura ${position}`} />);

    expect(screen.getByAltText('Miniatura 1')).toBeInTheDocument();
    expect(screen.getByAltText('Miniatura 2')).toBeInTheDocument();
    expect(screen.getByAltText('Miniatura 3')).toBeInTheDocument();
  });

  it('marks the thumbnail matching activeIndex with aria-current and no other', () => {
    const { container } = render(<ImageGallery imageUrls={imageUrls} activeIndex={1} />);

    const thumbs = container.querySelectorAll('.image-gallery__thumb');
    expect(thumbs[0]).not.toHaveAttribute('aria-current');
    expect(thumbs[1]).toHaveAttribute('aria-current', 'true');
    expect(thumbs[2]).not.toHaveAttribute('aria-current');
  });

  it('calls onSelect with the clicked thumbnail index', () => {
    const onSelect = vi.fn();
    const { container } = render(<ImageGallery imageUrls={imageUrls} onSelect={onSelect} />);

    const thumbs = container.querySelectorAll('.image-gallery__thumb');
    fireEvent.click(thumbs[2]);

    expect(onSelect).toHaveBeenCalledTimes(1);
    expect(onSelect).toHaveBeenCalledWith(2);
  });

  it('does not throw when onSelect is not provided', () => {
    const { container } = render(<ImageGallery imageUrls={imageUrls} />);

    const thumbs = container.querySelectorAll('.image-gallery__thumb');
    expect(() => fireEvent.click(thumbs[0])).not.toThrow();
  });
});
