import { afterEach, describe, expect, it, vi } from 'vitest';
import { copyToClipboard } from './clipboard';

/** Overrides `window.isSecureContext` (a read-only getter in jsdom) for a single test. */
function setSecureContext(value: boolean) {
  Object.defineProperty(window, 'isSecureContext', {
    value,
    configurable: true,
  });
}

/** Overrides `navigator.clipboard`, which jsdom does not implement by default. */
function setClipboard(clipboard: { writeText: (text: string) => Promise<void> } | undefined) {
  Object.defineProperty(navigator, 'clipboard', {
    value: clipboard,
    configurable: true,
  });
}

/** jsdom does not implement `document.execCommand` at all, so `vi.spyOn` can't attach to it — define it fresh each time. */
function stubExecCommand(returnValue: boolean) {
  const mock = vi.fn().mockReturnValue(returnValue);
  Object.defineProperty(document, 'execCommand', {
    value: mock,
    configurable: true,
    writable: true,
  });
  return mock;
}

function clearBody() {
  while (document.body.firstChild) {
    document.body.removeChild(document.body.firstChild);
  }
}

afterEach(() => {
  vi.restoreAllMocks();
  clearBody();
  setSecureContext(false);
  setClipboard(undefined);
});

describe('copyToClipboard', () => {
  it('resolves false for empty text without touching the clipboard or the DOM', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    setSecureContext(true);
    setClipboard({ writeText });

    const result = await copyToClipboard('');

    expect(result).toBe(false);
    expect(writeText).not.toHaveBeenCalled();
  });

  it('uses navigator.clipboard.writeText when isSecureContext is true', async () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    setSecureContext(true);
    setClipboard({ writeText });
    const execCommandMock = stubExecCommand(true);

    const result = await copyToClipboard('https://example.com/products/1');

    expect(result).toBe(true);
    expect(writeText).toHaveBeenCalledWith('https://example.com/products/1');
    expect(execCommandMock).not.toHaveBeenCalled();
  });

  it('falls back to legacy execCommand copy when isSecureContext is false (HTTP deploy)', async () => {
    setSecureContext(false);
    setClipboard({ writeText: vi.fn().mockResolvedValue(undefined) });
    const execCommandMock = stubExecCommand(true);

    const result = await copyToClipboard('https://example.com/products/1');

    expect(result).toBe(true);
    expect(execCommandMock).toHaveBeenCalledWith('copy');
    // The temporary textarea is removed again once the copy attempt is done.
    expect(document.querySelector('textarea')).toBeNull();
  });

  it('falls back to legacy copy when the async Clipboard API rejects', async () => {
    setSecureContext(true);
    setClipboard({ writeText: vi.fn().mockRejectedValue(new Error('denied')) });
    const execCommandMock = stubExecCommand(true);

    const result = await copyToClipboard('https://example.com/products/1');

    expect(result).toBe(true);
    expect(execCommandMock).toHaveBeenCalledWith('copy');
  });

  it('falls back to legacy copy when navigator.clipboard does not exist', async () => {
    setSecureContext(true);
    setClipboard(undefined);
    const execCommandMock = stubExecCommand(true);

    const result = await copyToClipboard('https://example.com/products/1');

    expect(result).toBe(true);
    expect(execCommandMock).toHaveBeenCalledWith('copy');
  });

  it('resolves false when the legacy execCommand copy is rejected by the browser', async () => {
    setSecureContext(false);
    stubExecCommand(false);

    const result = await copyToClipboard('https://example.com/products/1');

    expect(result).toBe(false);
  });

  it('appends the temporary textarea inside an open modal instead of document.body', async () => {
    setSecureContext(false);
    const modal = document.createElement('div');
    modal.className = 'modal show';
    document.body.appendChild(modal);
    let textareaHost: ParentNode | null = null;
    Object.defineProperty(document, 'execCommand', {
      value: vi.fn().mockImplementation(() => {
        textareaHost = document.querySelector('textarea')?.parentNode ?? null;
        return true;
      }),
      configurable: true,
      writable: true,
    });

    await copyToClipboard('https://example.com/products/1');

    expect(textareaHost).toBe(modal);
  });
});
