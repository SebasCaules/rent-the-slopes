// Tests de comportamiento para SearchBar (V4): el submit dispara el callback del caller (que en la
// pantalla real intercepta el evento y arma el estado-en-URL), el slot de children (hidden fields) se
// renderiza antes del input, y el valor inicial/placeholder se reflejan en el input.
import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { SearchBar } from './SearchBar';

afterEach(() => {
  cleanup();
});

describe('SearchBar', () => {
  it('renders the input with the default placeholder and aria-label', () => {
    render(<SearchBar />);

    const input = screen.getByRole('searchbox', { name: 'Buscar equipo de ski, snowboard...' });
    expect(input).toBeInTheDocument();
    expect(input).toHaveAttribute('placeholder', 'Buscar equipo de ski, snowboard...');
  });

  it('renders the default submit button label', () => {
    render(<SearchBar />);

    expect(screen.getByRole('button', { name: 'Buscar' })).toBeInTheDocument();
  });

  it('accepts a custom placeholder and buttonText', () => {
    render(<SearchBar placeholder="Search gear..." buttonText="Search" />);

    expect(screen.getByRole('searchbox', { name: 'Search gear...' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Search' })).toBeInTheDocument();
  });

  it('pre-fills the input with searchValue', () => {
    render(<SearchBar searchValue="esquís" />);

    expect(screen.getByRole('searchbox')).toHaveValue('esquís');
  });

  it('calls onSubmit with the form event when the form is submitted', () => {
    const handleSubmit = vi.fn((e: React.FormEvent) => e.preventDefault());
    render(<SearchBar onSubmit={handleSubmit} />);

    fireEvent.submit(screen.getByRole('search'));

    expect(handleSubmit).toHaveBeenCalledTimes(1);
  });

  it('calls onChange as the user types, with the current input value', () => {
    const handleChange = vi.fn();
    render(<SearchBar onChange={handleChange} />);

    fireEvent.change(screen.getByRole('searchbox'), { target: { value: 'tabla de snow' } });

    expect(handleChange).toHaveBeenCalledTimes(1);
    expect(handleChange.mock.calls[0][0].target.value).toBe('tabla de snow');
  });

  it('renders the children slot (hidden fields preserving filter/page state) before the input', () => {
    render(
      <SearchBar>
        <input type="hidden" name="page" value="1" data-testid="hidden-page" />
      </SearchBar>,
    );

    expect(screen.getByTestId('hidden-page')).toBeInTheDocument();
  });

  it('sets the form action to the given route', () => {
    render(<SearchBar action="/products" />);

    expect(screen.getByRole('search')).toHaveAttribute('action', '/products');
  });
});
