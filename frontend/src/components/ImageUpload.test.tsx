import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ImageUpload } from './ImageUpload';

afterEach(() => {
  cleanup();
});

function makeFile(name: string, type = 'image/png'): File {
  return new File(['contenido'], name, { type });
}

describe('ImageUpload', () => {
  it('renders the title, description and hint text', () => {
    render(
      <ImageUpload
        title="Subí tus fotos"
        description="Formatos aceptados: PNG, JPG"
        hintText="Máximo 10MB por imagen"
      />,
    );

    expect(screen.getByText('Subí tus fotos')).toBeInTheDocument();
    expect(screen.getByText('Formatos aceptados: PNG, JPG')).toBeInTheDocument();
    expect(screen.getByText('Máximo 10MB por imagen')).toBeInTheDocument();
  });

  it('renders the default summary text when none is provided', () => {
    render(<ImageUpload title="Subí tus fotos" />);

    expect(screen.getByText('No seleccionaste imágenes todavía.')).toBeInTheDocument();
  });

  it('renders a custom summary text when provided', () => {
    render(<ImageUpload title="Subí tus fotos" summaryText="2 imágenes seleccionadas" />);

    expect(screen.getByText('2 imágenes seleccionadas')).toBeInTheDocument();
  });

  it('defaults accept to image/png,image/jpeg and multiple to true', () => {
    const { container } = render(<ImageUpload title="Subí tus fotos" id="up-1" />);

    const input = container.querySelector('input[type="file"]') as HTMLInputElement;
    expect(input.accept).toBe('image/png,image/jpeg');
    expect(input.multiple).toBe(true);
  });

  it('respects custom accept and multiple={false}', () => {
    const { container } = render(
      <ImageUpload title="Subí tus fotos" id="up-2" accept="image/png" multiple={false} />,
    );

    const input = container.querySelector('input[type="file"]') as HTMLInputElement;
    expect(input.accept).toBe('image/png');
    expect(input.multiple).toBe(false);
  });

  it('calls onFilesSelected with the chosen files when the user picks files', () => {
    const onFilesSelected = vi.fn();
    const { container } = render(
      <ImageUpload title="Subí tus fotos" id="up-3" onFilesSelected={onFilesSelected} />,
    );

    const input = container.querySelector('input[type="file"]') as HTMLInputElement;
    const file1 = makeFile('foto1.png');
    const file2 = makeFile('foto2.jpg', 'image/jpeg');

    fireEvent.change(input, { target: { files: [file1, file2] } });

    expect(onFilesSelected).toHaveBeenCalledTimes(1);
    expect(onFilesSelected).toHaveBeenCalledWith([file1, file2]);
  });

  it('calls onFilesSelected with an empty array when the selection is cleared', () => {
    const onFilesSelected = vi.fn();
    const { container } = render(
      <ImageUpload title="Subí tus fotos" id="up-4" onFilesSelected={onFilesSelected} />,
    );

    const input = container.querySelector('input[type="file"]') as HTMLInputElement;
    fireEvent.change(input, { target: { files: [] } });

    expect(onFilesSelected).toHaveBeenCalledWith([]);
  });

  it('renders the CTA text and the error message with the error classes when error is set', () => {
    const { container } = render(
      <ImageUpload title="Subí tus fotos" ctaText="o navegá" error="Subí al menos una imagen" />,
    );

    expect(screen.getByText('o navegá')).toBeInTheDocument();
    expect(screen.getByText('Subí al menos una imagen')).toBeInTheDocument();
    expect(container.querySelector('.publish-upload-shell--error')).not.toBeNull();
    expect(container.querySelector('.publish-upload__input--error')).not.toBeNull();
  });
});
