import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ReviewCard } from './ReviewCard';

afterEach(() => {
  cleanup();
});

describe('ReviewCard', () => {
  it('renders author, date and rating (score + filled/empty stars)', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(
      <ReviewCard authorName="Juana Pérez" createdAtText="10/07/2026" rating={3} />,
    );

    // 3. Assert
    expect(screen.getByText('Juana Pérez')).toBeInTheDocument();
    expect(screen.getByText('10/07/2026')).toBeInTheDocument();
    expect(screen.getByText('3')).toBeInTheDocument();
    const filled = container.querySelectorAll('.review-star--filled');
    const empty = container.querySelectorAll('.review-star--empty');
    expect(filled).toHaveLength(3);
    expect(empty).toHaveLength(2);
  });

  it('does not render the author row when authorName is omitted', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(<ReviewCard createdAtText="10/07/2026" rating={4} />);

    // 3. Assert
    expect(container.querySelector('.review-card__author')).toBeNull();
  });

  it('renders the comment only when provided', () => {
    // 1. Arrange / 2. Exercise — no comment
    const { container, rerender } = render(<ReviewCard createdAtText="10/07/2026" rating={5} />);
    expect(container.querySelector('.review-card__comment')).toBeNull();

    // 2b. Exercise — with comment
    rerender(<ReviewCard createdAtText="10/07/2026" rating={5} comment="Excelente producto" />);

    // 3. Assert
    expect(screen.getByText('Excelente producto')).toBeInTheDocument();
  });

  it('renders a photo button per photoUrl and forwards the index on click', () => {
    // 1. Arrange
    const onPhotoClick = vi.fn();
    const photoUrls = ['/api/images/1', '/api/images/2'];

    // 2. Exercise
    render(<ReviewCard createdAtText="10/07/2026" rating={5} photoUrls={photoUrls} onPhotoClick={onPhotoClick} />);
    const buttons = screen.getAllByRole('button');
    fireEvent.click(buttons[1]);

    // 3. Assert
    expect(buttons).toHaveLength(2);
    expect(onPhotoClick).toHaveBeenCalledWith(1);
  });

  it('renders no photo grid when photoUrls is empty', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(<ReviewCard createdAtText="10/07/2026" rating={5} />);

    // 3. Assert
    expect(container.querySelector('.review-card__photos')).toBeNull();
  });

  it('renders the provider reply block with label, text and posted date when reply is present', () => {
    // 1. Arrange / 2. Exercise
    render(
      <ReviewCard
        createdAtText="10/07/2026"
        rating={5}
        reply="Gracias por tu reseña"
        replyCreatedAtText="12/07/2026"
        replyLabel="Respuesta del propietario"
        replyPostedText={(date) => `Respondida el ${date}`}
      />,
    );

    // 3. Assert
    expect(screen.getByText('Respuesta del propietario')).toBeInTheDocument();
    expect(screen.getByText('Gracias por tu reseña')).toBeInTheDocument();
    expect(screen.getByText('Respondida el 12/07/2026')).toBeInTheDocument();
  });

  it('renders the reply block without the posted date when replyCreatedAtText is absent', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(
      <ReviewCard createdAtText="10/07/2026" rating={5} reply="Gracias" replyPostedText={(d) => `Respondida el ${d}`} />,
    );

    // 3. Assert
    expect(screen.getByText('Gracias')).toBeInTheDocument();
    expect(container.querySelector('.review-card__reply-date')).toBeNull();
  });

  it('renders no reply block when reply is absent', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(<ReviewCard createdAtText="10/07/2026" rating={5} />);

    // 3. Assert
    expect(container.querySelector('.review-card__reply')).toBeNull();
  });

  it('sets the rating aria-label via ratingAriaText', () => {
    // 1. Arrange / 2. Exercise
    render(
      <ReviewCard createdAtText="10/07/2026" rating={4} ratingAriaText={(score) => `${score} out of 5`} />,
    );

    // 3. Assert
    expect(screen.getByRole('img', { name: '4 out of 5' })).toBeInTheDocument();
  });
});
