import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ProductBasicFields } from './ProductBasicFields';

afterEach(() => {
  cleanup();
});

const CATEGORY_OPTIONS = [
  { value: 'CLOTHING', label: 'Ropa' },
  { value: 'EQUIPMENT', label: 'Equipo' },
];

describe('ProductBasicFields', () => {
  it('renders the section title and every field label', () => {
    render(<ProductBasicFields />);

    expect(screen.getByText('Detalles del producto')).toBeInTheDocument();
    expect(screen.getByLabelText('Título del producto *')).toBeInTheDocument();
    expect(screen.getByLabelText('Descripción *')).toBeInTheDocument();
    expect(screen.getByLabelText('Ubicación *')).toBeInTheDocument();
    expect(screen.getByLabelText('Categoría *')).toBeInTheDocument();
    expect(screen.getByLabelText('Marca')).toBeInTheDocument();
    expect(screen.getByLabelText('Talla *')).toBeInTheDocument();
    expect(screen.getByLabelText('Género *')).toBeInTheDocument();
    expect(screen.getByLabelText('Condición *')).toBeInTheDocument();
  });

  it('emits onChange for the title field with the typed value', () => {
    const onChange = vi.fn();
    render(<ProductBasicFields title={{ value: '', onChange }} />);

    fireEvent.change(screen.getByLabelText('Título del producto *'), {
      target: { value: 'Tabla de snowboard' },
    });

    expect(onChange).toHaveBeenCalledWith('Tabla de snowboard');
  });

  it('emits onChange for the description field with the typed value', () => {
    const onChange = vi.fn();
    render(<ProductBasicFields description={{ value: '', onChange }} />);

    fireEvent.change(screen.getByLabelText('Descripción *'), {
      target: { value: 'Excelente estado' },
    });

    expect(onChange).toHaveBeenCalledWith('Excelente estado');
  });

  it('emits onChange for the brand field with the typed value', () => {
    const onChange = vi.fn();
    render(<ProductBasicFields brand={{ value: '', onChange }} />);

    fireEvent.change(screen.getByLabelText('Marca'), { target: { value: 'Rossignol' } });

    expect(onChange).toHaveBeenCalledWith('Rossignol');
  });

  it('emits onChange for the category select with the chosen value', () => {
    const onChange = vi.fn();
    render(
      <ProductBasicFields category={{ value: '', onChange, options: CATEGORY_OPTIONS }} />,
    );

    fireEvent.change(screen.getByLabelText('Categoría *'), { target: { value: 'EQUIPMENT' } });

    expect(onChange).toHaveBeenCalledWith('EQUIPMENT');
  });

  it('paints the per-field error message coming from an ErrorDto for title/brand/category', () => {
    render(
      <ProductBasicFields
        title={{ value: '', error: 'El título es obligatorio' }}
        brand={{ value: '', error: 'La marca es demasiado larga' }}
        category={{ value: '', error: 'Categoría inválida', options: CATEGORY_OPTIONS }}
      />,
    );

    expect(screen.getByText('El título es obligatorio')).toBeInTheDocument();
    expect(screen.getByText('La marca es demasiado larga')).toBeInTheDocument();
    expect(screen.getByText('Categoría inválida')).toBeInTheDocument();
  });

  it('renders the request-a-location chip pointing to the given href', () => {
    render(<ProductBasicFields locationRequestHref="/locations/request" />);

    const chip = screen.getByText('¿No encontrás tu ubicación? Solicitá una nueva').closest('a');
    expect(chip).toHaveAttribute('href', '/locations/request');
  });

  it('respects message overrides', () => {
    render(<ProductBasicFields messages={{ sectionTitle: 'Product details' }} />);

    expect(screen.getByText('Product details')).toBeInTheDocument();
  });
});
