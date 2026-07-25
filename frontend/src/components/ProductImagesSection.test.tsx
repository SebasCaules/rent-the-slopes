import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ProductImagesSection } from './ProductImagesSection';

afterEach(() => {
  cleanup();
});

describe('ProductImagesSection', () => {
  it('renders the hidden empty grid when there are no previews', () => {
    const { container } = render(
      <ProductImagesSection title="Imágenes" description="Subí fotos del producto" hintText="Hasta 7 imágenes" />,
    );

    expect(container.querySelector('.image-preview-grid.is-hidden')).not.toBeNull();
  });

  it('renders one card per preview, with the cover badge only on the first', () => {
    render(
      <ProductImagesSection
        title="Imágenes"
        description="Subí fotos del producto"
        hintText="Hasta 7 imágenes"
        previewImages={['blob:a', 'blob:b']}
      />,
    );

    expect(screen.getAllByRole('img')).toHaveLength(2);
    expect(screen.getByText('Portada')).toBeInTheDocument();
  });

  it('calls onRemovePreview with the card index when its delete button is clicked', () => {
    const onRemovePreview = vi.fn();
    render(
      <ProductImagesSection
        title="Imágenes"
        description="Subí fotos del producto"
        hintText="Hasta 7 imágenes"
        previewImages={['blob:a', 'blob:b']}
        onRemovePreview={onRemovePreview}
      />,
    );

    const deleteButtons = screen.getAllByLabelText('Eliminar imagen');
    fireEvent.click(deleteButtons[1]);

    expect(onRemovePreview).toHaveBeenCalledWith(1);
  });

  it('calls onFilesSelected with the picked files', () => {
    const onFilesSelected = vi.fn();
    const { container } = render(
      <ProductImagesSection
        title="Imágenes"
        description="Subí fotos del producto"
        hintText="Hasta 7 imágenes"
        onFilesSelected={onFilesSelected}
      />,
    );

    const input = container.querySelector('input[type="file"]') as HTMLInputElement;
    const file = new File(['x'], 'foto.png', { type: 'image/png' });
    fireEvent.change(input, { target: { files: [file] } });

    expect(onFilesSelected).toHaveBeenCalledWith([file]);
  });

  it('applies the dragging/dragover classes from isDragging/isDragOver and wires dragHandlersFor', () => {
    const onDragStart = vi.fn();
    const dragHandlersFor = vi.fn(() => ({
      draggable: true,
      onDragStart,
      onDragEnd: vi.fn(),
      onDragOver: vi.fn(),
      onDragLeave: vi.fn(),
      onDrop: vi.fn(),
    }));

    const { container } = render(
      <ProductImagesSection
        title="Imágenes"
        description="Subí fotos del producto"
        hintText="Hasta 7 imágenes"
        previewImages={['blob:a', 'blob:b']}
        dragHandlersFor={dragHandlersFor}
        isDragging={(i) => i === 0}
        isDragOver={(i) => i === 1}
      />,
    );

    const cards = container.querySelectorAll('.image-preview-card');
    expect(cards[0]).toHaveClass('image-preview-card--dragging');
    expect(cards[1]).toHaveClass('image-preview-card--dragover');

    fireEvent.dragStart(cards[0]);
    expect(onDragStart).toHaveBeenCalledTimes(1);
  });

  it('renders the size-validation error', () => {
    render(
      <ProductImagesSection
        title="Imágenes"
        description="Subí fotos del producto"
        hintText="Hasta 7 imágenes"
        error="El archivo supera el tamaño máximo de 10MB"
      />,
    );

    expect(screen.getByText('El archivo supera el tamaño máximo de 10MB')).toBeInTheDocument();
  });
});
