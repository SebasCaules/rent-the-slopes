import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AdminReportsListModal } from './AdminReportsListModal';
import type { ReportData } from './AdminReportItem';

afterEach(() => {
  cleanup();
});

const REPORTS: ReportData[] = [
  {
    id: 1,
    statusName: 'PENDING',
    statusLabel: 'Pendiente',
    dateText: '24/07/2026 14:30',
    reporterEmail: 'a@example.com',
    reasonName: 'SPAM_DUPLICATE',
    reasonLabel: 'Spam o duplicado',
  },
  {
    id: 2,
    statusName: 'RESOLVED',
    statusLabel: 'Resuelto',
    dateText: '25/07/2026 09:00',
    reporterEmail: 'b@example.com',
    reasonName: 'OTHER',
    reasonLabel: 'Otro',
  },
];

describe('AdminReportsListModal', () => {
  it('renders nothing when open is false', () => {
    const { container } = render(
      <MemoryRouter>
        <AdminReportsListModal open={false} title="Reportes" reports={REPORTS} />
      </MemoryRouter>,
    );

    expect(container).toBeEmptyDOMElement();
  });

  it('renders the title, subtitle and one AdminReportItem per report', () => {
    render(
      <MemoryRouter>
        <AdminReportsListModal open title="Reportes de este producto" subtitle="4 reportes" reports={REPORTS} />
      </MemoryRouter>,
    );

    expect(screen.getByRole('heading', { name: /Reportes de este producto/ })).toBeInTheDocument();
    expect(screen.getByText('4 reportes')).toBeInTheDocument();
    expect(screen.getByText('#1')).toBeInTheDocument();
    expect(screen.getByText('#2')).toBeInTheDocument();
  });

  it('renders the empty-state message when reports is empty', () => {
    render(
      <MemoryRouter>
        <AdminReportsListModal open title="Reportes" reports={[]} emptyLabel="Sin reportes." />
      </MemoryRouter>,
    );

    expect(screen.getByText('Sin reportes.')).toBeInTheDocument();
  });

  it('renders the header cover image when headerCoverImageUrl is provided', () => {
    render(
      <MemoryRouter>
        <AdminReportsListModal open title="Reportes" reports={REPORTS} headerCoverImageUrl="/images/9" />
      </MemoryRouter>,
    );

    const cover = document.querySelector('.admin-reports-modal__cover');
    expect(cover).toHaveAttribute('src', '/images/9');
    expect(document.querySelector('.admin-reports-modal__avatar')).toBeNull();
  });

  it('prefers the header cover image over the avatar when both are provided', () => {
    render(
      <MemoryRouter>
        <AdminReportsListModal
          open
          title="Reportes"
          reports={REPORTS}
          headerCoverImageUrl="/images/9"
          headerAvatarUrl="/images/avatar"
        />
      </MemoryRouter>,
    );

    expect(document.querySelector('.admin-reports-modal__cover')).not.toBeNull();
    expect(document.querySelector('.admin-reports-modal__avatar')).toBeNull();
  });

  it('renders the header avatar when only headerAvatarUrl is provided', () => {
    render(
      <MemoryRouter>
        <AdminReportsListModal open title="Reportes" reports={REPORTS} headerAvatarUrl="/images/avatar" />
      </MemoryRouter>,
    );

    expect(document.querySelector('.admin-reports-modal__avatar')).toHaveAttribute('src', '/images/avatar');
  });

  it('builds each report detail link via reportTo', () => {
    render(
      <MemoryRouter>
        <AdminReportsListModal
          open
          title="Reportes"
          reports={REPORTS}
          reportTo={(id) => `/admin/reports/${id}`}
        />
      </MemoryRouter>,
    );

    const links = screen.getAllByText('Ver detalle');
    expect(links[0].closest('a')).toHaveAttribute('href', '/admin/reports/1');
    expect(links[1].closest('a')).toHaveAttribute('href', '/admin/reports/2');
  });

  it('forwards showProductColumn to every AdminReportItem', () => {
    render(
      <MemoryRouter>
        <AdminReportsListModal
          open
          title="Reportes"
          reports={[{ ...REPORTS[0], productTitle: 'Casco', productTo: '/products/5' }]}
          showProductColumn
        />
      </MemoryRouter>,
    );

    expect(screen.getByText('Casco')).toBeInTheDocument();
  });

  it('forwards the item label props to every AdminReportItem (i18n fix)', () => {
    render(
      <MemoryRouter>
        <AdminReportsListModal
          open
          title="Reports"
          reports={[{ ...REPORTS[0], productTitle: 'Helmet', productTo: '/products/5' }]}
          showProductColumn
          productLabel="Product"
          reporterLabel="Reported by"
          reasonRowLabel="Reason"
          commentsLabel="Comments"
          viewDetailLabel="View detail"
        />
      </MemoryRouter>,
    );

    expect(screen.getByText('Product')).toBeInTheDocument();
    expect(screen.getByText('Reported by')).toBeInTheDocument();
    expect(screen.getByText('Reason')).toBeInTheDocument();
    expect(screen.getAllByText('View detail').length).toBeGreaterThan(0);
    // Never falls back to AdminReportItem's hardcoded Spanish defaults when labels are provided.
    expect(screen.queryByText('Producto')).not.toBeInTheDocument();
    expect(screen.queryByText('Ver detalle')).not.toBeInTheDocument();
  });

  it('calls onClose when the corner X is clicked', () => {
    const onClose = vi.fn();
    render(
      <MemoryRouter>
        <AdminReportsListModal open title="Reportes" reports={REPORTS} onClose={onClose} closeLabel="Cerrar" />
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Cerrar' }));

    expect(onClose).toHaveBeenCalledTimes(1);
  });
});
