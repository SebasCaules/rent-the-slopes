import { afterEach, describe, expect, it, vi } from 'vitest';
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ShareLinkModal } from './ShareLinkModal';
import { copyToClipboard } from '../lib/clipboard';

vi.mock('../lib/clipboard', () => ({
  copyToClipboard: vi.fn(),
}));

const copyToClipboardMock = vi.mocked(copyToClipboard);
const SHARE_URL = 'https://example.com/products/1';

afterEach(() => {
  cleanup();
  vi.useRealTimers();
  copyToClipboardMock.mockReset();
});

describe('ShareLinkModal', () => {
  it('renders nothing when open is false', () => {
    const { container } = render(<ShareLinkModal open={false} shareUrl={SHARE_URL} />);

    expect(container).toBeEmptyDOMElement();
  });

  it('renders the default Spanish text and the share URL when open', () => {
    render(<ShareLinkModal open shareUrl={SHARE_URL} />);

    expect(screen.getByRole('heading', { name: 'Compartir publicación' })).toBeInTheDocument();
    expect(
      screen.getByText('Copiá este link para compartirlo con quien quieras.'),
    ).toBeInTheDocument();
    expect(screen.getByDisplayValue(SHARE_URL)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Copiar link' })).toBeInTheDocument();
    expect(screen.getByText('o compartir en')).toBeInTheDocument();
  });

  it('overrides every text prop when the caller passes translated strings (D-a fallback)', () => {
    render(
      <ShareLinkModal
        open
        shareUrl={SHARE_URL}
        title="Share listing"
        subtitle="Copy this link"
        copyLabel="Copy link"
        shareViaLabel="or share via"
        whatsappAria="Share on WhatsApp"
        facebookAria="Share on Facebook"
        closeLabel="Close"
      />,
    );

    expect(screen.getByRole('heading', { name: 'Share listing' })).toBeInTheDocument();
    expect(screen.getByText('Copy this link')).toBeInTheDocument();
    expect(screen.getByText('or share via')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Copy link' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Share on WhatsApp' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Share on Facebook' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Close' })).toBeInTheDocument();
  });

  it('builds the WhatsApp and Facebook share hrefs from the encoded shareUrl', () => {
    const urlWithQuery = 'https://example.com/products/1?ref=share';
    render(<ShareLinkModal open shareUrl={urlWithQuery} />);

    const encoded = encodeURIComponent(urlWithQuery);
    expect(screen.getByRole('link', { name: 'Compartir en WhatsApp' })).toHaveAttribute(
      'href',
      `https://wa.me/?text=${encoded}`,
    );
    expect(screen.getByRole('link', { name: 'Compartir en Facebook' })).toHaveAttribute(
      'href',
      `https://www.facebook.com/sharer/sharer.php?u=${encoded}`,
    );
  });

  it('calls onClose when the corner X is clicked', () => {
    const onClose = vi.fn();
    render(<ShareLinkModal open onClose={onClose} shareUrl={SHARE_URL} />);

    fireEvent.click(screen.getByRole('button', { name: 'Cerrar' }));

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('copies via copyToClipboard, flashes the success icon for 1500ms, and calls onCopy', async () => {
    vi.useFakeTimers();
    copyToClipboardMock.mockResolvedValue(true);
    const onCopy = vi.fn();
    render(<ShareLinkModal open onCopy={onCopy} shareUrl={SHARE_URL} />);

    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: 'Copiar link' }));
      await Promise.resolve();
      await Promise.resolve();
    });

    expect(copyToClipboardMock).toHaveBeenCalledWith(SHARE_URL);
    expect(onCopy).toHaveBeenCalledTimes(1);
    expect(document.querySelector('.bi-check2')).not.toBeNull();
    expect(document.querySelector('.bi-copy')).toBeNull();

    await act(async () => {
      vi.advanceTimersByTime(1500);
    });

    expect(document.querySelector('.bi-check2')).toBeNull();
    expect(document.querySelector('.bi-copy')).not.toBeNull();
  });

  it('does not flash the success icon or call onCopy when the copy fails', async () => {
    copyToClipboardMock.mockResolvedValue(false);
    const onCopy = vi.fn();
    render(<ShareLinkModal open onCopy={onCopy} shareUrl={SHARE_URL} />);

    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: 'Copiar link' }));
      await Promise.resolve();
    });

    expect(copyToClipboardMock).toHaveBeenCalledWith(SHARE_URL);
    expect(onCopy).not.toHaveBeenCalled();
    expect(document.querySelector('.bi-check2')).toBeNull();
  });

  it('resets the copied state when the modal is closed and reopened', async () => {
    vi.useFakeTimers();
    copyToClipboardMock.mockResolvedValue(true);
    const { rerender } = render(<ShareLinkModal open shareUrl={SHARE_URL} />);

    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: 'Copiar link' }));
      await Promise.resolve();
      await Promise.resolve();
    });
    expect(document.querySelector('.bi-check2')).not.toBeNull();

    rerender(<ShareLinkModal open={false} shareUrl={SHARE_URL} />);
    rerender(<ShareLinkModal open shareUrl={SHARE_URL} />);

    expect(document.querySelector('.bi-check2')).toBeNull();
    expect(document.querySelector('.bi-copy')).not.toBeNull();
  });
});
