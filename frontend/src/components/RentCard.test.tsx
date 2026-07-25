// Tests de comportamiento para RentCard (S-F2.0): banner + acción por celda de la matriz
// role x status, estado por instancia del carrusel (mismo patrón que ProductCard.test.tsx), y
// el kebab "Reservar de nuevo" solo para renter + reserva terminal.
import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { RentCard } from './RentCard';
import type { RentCardData } from './RentCard';

afterEach(() => {
  cleanup();
});

function baseRent(overrides: Partial<RentCardData> = {}): RentCardData {
  return {
    productTitle: 'Tabla de snowboard Burton',
    imageUrls: ['/img/a.jpg', '/img/b.jpg'],
    periodFromText: '12/07/2026',
    periodToText: '15/07/2026',
    otherPartyName: 'Juana Pérez',
    totalAmount: 15000,
    currencySymbol: '$',
    status: 'PENDING',
    location: 'Bariloche',
    ...overrides,
  };
}

describe('RentCard', () => {
  it('navigates each carousel independently when two cards are mounted together', () => {
    render(
      <MemoryRouter>
        <RentCard
          rent={baseRent({ productTitle: 'Card A', status: 'PAYMENT_PENDING' })}
          role="provider"
          to="/rents/1"
        />
        <RentCard
          rent={baseRent({ productTitle: 'Card B', status: 'PAYMENT_PENDING' })}
          role="provider"
          to="/rents/2"
        />
      </MemoryRouter>,
    );

    const cardAImages = screen.getAllByAltText('Card A');
    const cardBImages = screen.getAllByAltText('Card B');
    expect(cardAImages[0]).toHaveClass('product-card__image--active');
    expect(cardBImages[0]).toHaveClass('product-card__image--active');

    const nextButtons = screen.getAllByRole('button', { name: 'Foto siguiente' });
    fireEvent.click(nextButtons[0]);

    expect(screen.getAllByAltText('Card A')[1]).toHaveClass('product-card__image--active');
    expect(screen.getAllByAltText('Card B')[0]).toHaveClass('product-card__image--active');
  });

  describe('role x status action matrix', () => {
    it('provider + PENDING renders Aceptar/Rechazar and fires the callbacks', () => {
      const onAccept = vi.fn();
      const onReject = vi.fn();
      render(
        <MemoryRouter>
          <RentCard
            rent={baseRent({ status: 'PENDING' })}
            role="provider"
            to="/rents/1"
            onAccept={onAccept}
            onReject={onReject}
          />
        </MemoryRouter>,
      );

      fireEvent.click(screen.getByRole('button', { name: 'Rechazar' }));
      fireEvent.click(screen.getByRole('button', { name: 'Aceptar' }));
      expect(onReject).toHaveBeenCalledTimes(1);
      expect(onAccept).toHaveBeenCalledTimes(1);
    });

    it('provider + PAYMENT_PENDING renders the "Revisar pago" CTA linking to the detail route', () => {
      render(
        <MemoryRouter>
          <RentCard rent={baseRent({ status: 'PAYMENT_PENDING' })} role="provider" to="/rents/1" />
        </MemoryRouter>,
      );

      const cta = screen.getByText('Revisar pago').closest('a');
      expect(cta).toHaveAttribute('href', '/rents/1');
    });

    it('provider + RETURN_PENDING renders the "Confirmar devolución" CTA', () => {
      render(
        <MemoryRouter>
          <RentCard rent={baseRent({ status: 'RETURN_PENDING' })} role="provider" to="/rents/1" />
        </MemoryRouter>,
      );

      expect(screen.getByText('Confirmar devolución')).toBeInTheDocument();
    });

    it('provider + APPROVED renders the "awaiting payment" info block', () => {
      render(
        <MemoryRouter>
          <RentCard rent={baseRent({ status: 'APPROVED' })} role="provider" to="/rents/1" />
        </MemoryRouter>,
      );

      expect(screen.getByText('Esperando respuesta')).toBeInTheDocument();
      expect(
        screen.getByRole('button', { name: 'Más información' }),
      ).toHaveAttribute('title', 'Esperando que el arrendatario confirme el pago');
    });

    it('renter + APPROVED renders the "Completar pago" CTA', () => {
      render(
        <MemoryRouter>
          <RentCard rent={baseRent({ status: 'APPROVED' })} role="renter" to="/rents/1" />
        </MemoryRouter>,
      );

      expect(screen.getByText('Completar pago')).toBeInTheDocument();
    });

    it('renter + PENDING renders the "awaiting approval" tooltip', () => {
      render(
        <MemoryRouter>
          <RentCard rent={baseRent({ status: 'PENDING' })} role="renter" to="/rents/1" />
        </MemoryRouter>,
      );

      expect(
        screen.getByRole('button', { name: 'Más información' }),
      ).toHaveAttribute('title', 'Esperando que el dueño acepte tu reserva');
    });

    it('renter + PAYMENT_PENDING renders the "payment in review" tooltip', () => {
      render(
        <MemoryRouter>
          <RentCard rent={baseRent({ status: 'PAYMENT_PENDING' })} role="renter" to="/rents/1" />
        </MemoryRouter>,
      );

      expect(
        screen.getByRole('button', { name: 'Más información' }),
      ).toHaveAttribute('title', 'Pago informado, esperando al dueño');
    });

    it('renter + finished + canReview renders the "Dejar reseña" CTA and fires onReview', () => {
      const onReview = vi.fn();
      render(
        <MemoryRouter>
          <RentCard
            rent={baseRent({ status: 'PAYMENT_ACCEPTED', finished: true, canReview: true })}
            role="renter"
            to="/rents/1"
            reviewTo="/rents/1/review"
            onReview={onReview}
          />
        </MemoryRouter>,
      );

      const cta = screen.getByText('Dejar reseña').closest('a');
      expect(cta).toHaveAttribute('href', '/rents/1/review');
      fireEvent.click(screen.getByRole('button', { name: 'Dejar reseña' }));
      expect(onReview).toHaveBeenCalledTimes(1);
    });

    it('renter + finished without canReview renders no action', () => {
      render(
        <MemoryRouter>
          <RentCard
            rent={baseRent({ status: 'PAYMENT_ACCEPTED', finished: true, canReview: false })}
            role="renter"
            to="/rents/1"
          />
        </MemoryRouter>,
      );

      expect(screen.queryByText('Dejar reseña')).not.toBeInTheDocument();
    });
  });

  describe('banner', () => {
    it('shows the confirmed-upcoming banner when completed but not finished', () => {
      render(
        <MemoryRouter>
          <RentCard
            rent={baseRent({ status: 'PAYMENT_ACCEPTED', finished: false })}
            role="renter"
            to="/rents/1"
          />
        </MemoryRouter>,
      );

      const banner = screen.getByText('Reserva confirmada — esperando inicio del alquiler');
      expect(banner.closest('.rent-card__banner')).toHaveClass('rent-card__banner--info');
    });

    it('shows the success banner + book-again kebab when finished', () => {
      render(
        <MemoryRouter>
          <RentCard
            rent={baseRent({ status: 'PAYMENT_ACCEPTED', finished: true })}
            role="renter"
            to="/rents/1"
          />
        </MemoryRouter>,
      );

      const banner = screen.getByText('Reserva completada');
      expect(banner.closest('.rent-card__banner')).toHaveClass('rent-card__banner--success');
      expect(screen.getByRole('button', { name: 'Más opciones' })).toBeInTheDocument();
    });

    it('shows the danger banner for REJECTED and the per-role outcome text', () => {
      render(
        <MemoryRouter>
          <RentCard rent={baseRent({ status: 'REJECTED' })} role="provider" to="/rents/1" />
        </MemoryRouter>,
      );

      const banner = screen.getByText('Rechazaste esta reserva');
      expect(banner.closest('.rent-card__banner')).toHaveClass('rent-card__banner--danger');
    });

    it('shows the warning banner for EXPIRED', () => {
      render(
        <MemoryRouter>
          <RentCard rent={baseRent({ status: 'EXPIRED' })} role="renter" to="/rents/1" />
        </MemoryRouter>,
      );

      const banner = screen.getByText('Reserva expirada');
      expect(banner.closest('.rent-card__banner')).toHaveClass('rent-card__banner--warning');
    });

    it('renders no banner for a still-active status without a finished flag', () => {
      render(
        <MemoryRouter>
          <RentCard rent={baseRent({ status: 'PENDING' })} role="renter" to="/rents/1" />
        </MemoryRouter>,
      );

      expect(document.querySelector('.rent-card__banner')).not.toBeInTheDocument();
    });
  });

  describe('book again kebab', () => {
    it('is hidden for provider even when the rent is terminal', () => {
      render(
        <MemoryRouter>
          <RentCard rent={baseRent({ status: 'REJECTED' })} role="provider" to="/rents/1" />
        </MemoryRouter>,
      );

      expect(screen.queryByRole('button', { name: 'Más opciones' })).not.toBeInTheDocument();
    });

    it('is hidden for renter when the rent is still active', () => {
      render(
        <MemoryRouter>
          <RentCard rent={baseRent({ status: 'PENDING' })} role="renter" to="/rents/1" />
        </MemoryRouter>,
      );

      expect(screen.queryByRole('button', { name: 'Más opciones' })).not.toBeInTheDocument();
    });

    it('opens on click and links to rentAgainTo when provided', () => {
      render(
        <MemoryRouter>
          <RentCard
            rent={baseRent({ status: 'REJECTED' })}
            role="renter"
            to="/rents/1"
            rentAgainTo="/products/42"
          />
        </MemoryRouter>,
      );

      fireEvent.click(screen.getByRole('button', { name: 'Más opciones' }));
      const bookAgainLink = screen.getByText('Reservar de nuevo').closest('a');
      expect(bookAgainLink).toHaveAttribute('href', '/products/42');
    });

    it('falls back to the onRentAgain callback when no rentAgainTo/rentAgainHref is given', () => {
      const onRentAgain = vi.fn();
      render(
        <MemoryRouter>
          <RentCard
            rent={baseRent({ status: 'REJECTED' })}
            role="renter"
            to="/rents/1"
            onRentAgain={onRentAgain}
          />
        </MemoryRouter>,
      );

      fireEvent.click(screen.getByRole('button', { name: 'Más opciones' }));
      fireEvent.click(screen.getByRole('button', { name: 'Reservar de nuevo' }));
      expect(onRentAgain).toHaveBeenCalledTimes(1);
    });
  });

  it('renders the period and counterparty text with role-specific labels', () => {
    const { container } = render(
      <MemoryRouter>
        <RentCard
          rent={baseRent({ status: 'PENDING', otherPartyName: 'Juana Pérez' })}
          role="provider"
          to="/rents/1"
        />
      </MemoryRouter>,
    );

    const subtitle = container.querySelector('.product-card__subtitle');
    expect(subtitle?.textContent).toContain('Reservado por:');
    expect(screen.getByText('Juana Pérez')).toBeInTheDocument();
  });

  it('lets a caller override every i18n text prop', () => {
    const { container } = render(
      <MemoryRouter>
        <RentCard
          rent={baseRent({ status: 'PENDING' })}
          role="provider"
          to="/rents/1"
          rejectText="Reject"
          acceptText="Accept"
          periodFromText="From"
          periodToText="to"
          rentedByText="Rented by:"
        />
      </MemoryRouter>,
    );

    expect(screen.getByRole('button', { name: 'Reject' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Accept' })).toBeInTheDocument();
    const subtitle = container.querySelector('.product-card__subtitle');
    expect(subtitle?.textContent).toContain('From');
    expect(subtitle?.textContent).toContain('Rented by:');
  });
});
