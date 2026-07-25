import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AdminReportItem } from './AdminReportItem';
import type { ReportData } from './AdminReportItem';

afterEach(() => {
  cleanup();
});

const BASE_REPORT: ReportData = {
  id: 42,
  statusName: 'PENDING',
  statusLabel: 'Pendiente',
  dateText: '24/07/2026 14:30',
  productTitle: 'Tabla de snowboard',
  productTo: '/products/7',
  reporterEmail: 'reporter@example.com',
  reasonName: 'FRAUDULENT_LISTING',
  reasonLabel: 'Publicación fraudulenta',
  comment: 'Parece una estafa.',
};

function renderItem(report: ReportData, props: Partial<Parameters<typeof AdminReportItem>[0]> = {}) {
  return render(
    <MemoryRouter>
      <ul>
        <AdminReportItem report={report} {...props} />
      </ul>
    </MemoryRouter>,
  );
}

describe('AdminReportItem', () => {
  it('renders the id, status badge and date header', () => {
    renderItem(BASE_REPORT);

    expect(screen.getByText('#42')).toBeInTheDocument();
    expect(screen.getByText('Pendiente')).toBeInTheDocument();
    expect(screen.getByText('24/07/2026 14:30')).toBeInTheDocument();
  });

  it('applies the status class matching statusName', () => {
    renderItem(BASE_REPORT);

    expect(screen.getByText('Pendiente').className).toContain('admin-report-badge--pending');
  });

  it('does not render the product row when showProduct is not set', () => {
    renderItem(BASE_REPORT);

    expect(screen.queryByText('Tabla de snowboard')).not.toBeInTheDocument();
    expect(screen.queryByText('Producto')).not.toBeInTheDocument();
  });

  it('renders the product row with a Link to productTo when showProduct is true', () => {
    renderItem(BASE_REPORT, { showProduct: true });

    expect(screen.getByText('Producto')).toBeInTheDocument();
    const link = screen.getByText('Tabla de snowboard').closest('a');
    expect(link).toHaveAttribute('href', '/products/7');
  });

  it('renders a placeholder cover when productImageUrl is absent', () => {
    renderItem(BASE_REPORT, { showProduct: true });

    const cover = document.querySelector('.admin-report-item__cover--placeholder');
    expect(cover).not.toBeNull();
  });

  it('renders the resolved cover image when productImageUrl is present', () => {
    renderItem({ ...BASE_REPORT, productImageUrl: '/images/9' }, { showProduct: true });

    const cover = document.querySelector('.admin-report-item__cover');
    expect(cover).toHaveAttribute('src', '/images/9');
    expect(cover?.className).not.toContain('placeholder');
  });

  it('renders the reporter email and an avatar placeholder when reporterAvatarUrl is absent', () => {
    renderItem(BASE_REPORT);

    expect(screen.getByText('reporter@example.com')).toBeInTheDocument();
    expect(document.querySelector('.admin-report-item__avatar--placeholder')).not.toBeNull();
  });

  it('renders the resolved reporter avatar when present', () => {
    renderItem({ ...BASE_REPORT, reporterAvatarUrl: '/images/3' });

    const avatar = document.querySelector('.admin-report-item__avatar');
    expect(avatar).toHaveAttribute('src', '/images/3');
  });

  it('renders the reason chip with its color modifier', () => {
    renderItem(BASE_REPORT);

    const chip = screen.getByText('Publicación fraudulenta').closest('span');
    expect(chip?.className).toContain('reason-chip--fraudulent');
  });

  it('renders the comment row only when comment is present', () => {
    const { rerender } = renderItem(BASE_REPORT);
    expect(screen.getByText('Parece una estafa.')).toBeInTheDocument();

    rerender(
      <MemoryRouter>
        <ul>
          <AdminReportItem report={{ ...BASE_REPORT, comment: undefined }} />
        </ul>
      </MemoryRouter>,
    );
    expect(screen.queryByText('Comentarios')).not.toBeInTheDocument();
  });

  it('renders the "Ver detalle" CTA pointing at detailTo', () => {
    renderItem(BASE_REPORT, { detailTo: '/admin/reports/42' });

    expect(screen.getByText('Ver detalle').closest('a')).toHaveAttribute('href', '/admin/reports/42');
  });

  it('renders the CTA as a non-navigating span when detailTo is not provided', () => {
    renderItem(BASE_REPORT);

    const cta = screen.getByText('Ver detalle').closest('a, span');
    expect(cta?.tagName).toBe('SPAN');
  });

  it('calls onDetail when the CTA is clicked', () => {
    const onDetail = vi.fn();
    renderItem(BASE_REPORT, { detailTo: '/admin/reports/42', onDetail });

    fireEvent.click(screen.getByText('Ver detalle'));

    expect(onDetail).toHaveBeenCalledTimes(1);
  });

  it('lets a caller override every row label', () => {
    renderItem(BASE_REPORT, {
      showProduct: true,
      productLabel: 'Product',
      reporterLabel: 'Reported by',
      reasonRowLabel: 'Reason',
      commentsLabel: 'Comments',
      viewDetailLabel: 'View detail',
    });

    expect(screen.getByText('Product')).toBeInTheDocument();
    expect(screen.getByText('Reported by')).toBeInTheDocument();
    expect(screen.getByText('Reason')).toBeInTheDocument();
    expect(screen.getByText('Comments')).toBeInTheDocument();
    expect(screen.getByText('View detail')).toBeInTheDocument();
  });
});
