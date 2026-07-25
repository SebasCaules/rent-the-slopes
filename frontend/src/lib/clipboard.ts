// HTTP-safe copy-to-clipboard helper — the SPA equivalent of
// `webapp/src/main/webapp/assets/js/clipboard-copy.js` (`window.pawCopyToClipboard`).
//
// Why this exists: the cátedra deploy is served over plain HTTP, not HTTPS.
// `navigator.clipboard` only exists in a secure context (HTTPS or localhost),
// so in production it is `undefined` and any code calling it directly fails
// silently. This helper only reaches for the async Clipboard API when
// `window.isSecureContext` is true, and otherwise falls back to the legacy
// `document.execCommand('copy')` path via a temporary off-screen textarea —
// which does work over plain HTTP.

/**
 * Legacy `execCommand('copy')` fallback used when the async Clipboard API is
 * unavailable (insecure/HTTP context, or the async attempt itself failed).
 */
function legacyCopy(text: string): boolean {
  if (typeof document === 'undefined') {
    return false;
  }

  const textarea = document.createElement('textarea');
  textarea.value = text;
  textarea.setAttribute('readonly', '');
  textarea.style.position = 'fixed';
  textarea.style.top = '0';
  textarea.style.left = '0';
  textarea.style.opacity = '0';

  // Append inside an open Bootstrap modal (if any), not <body>. A modal traps
  // focus: a textarea appended to <body> would lose focus/selection the
  // instant we call .select() (the trap forces focus back into the modal), so
  // execCommand('copy') would copy nothing — mirrors the JSP helper's fix for
  // the share-link-modal copy button.
  const host = document.querySelector<HTMLElement>('.modal.show') ?? document.body;
  host.appendChild(textarea);
  textarea.focus();
  textarea.select();
  textarea.setSelectionRange(0, textarea.value.length);

  let succeeded = false;
  try {
    succeeded = document.execCommand('copy');
  } catch {
    succeeded = false;
  }

  host.removeChild(textarea);
  return succeeded;
}

/**
 * Copies `text` to the clipboard, HTTP-safe. Resolves `true` when the copy
 * succeeded, `false` otherwise. Never throws.
 */
export async function copyToClipboard(text: string): Promise<boolean> {
  if (!text) {
    return false;
  }

  if (typeof navigator !== 'undefined' && navigator.clipboard && window.isSecureContext) {
    try {
      await navigator.clipboard.writeText(text);
      return true;
    } catch {
      return legacyCopy(text);
    }
  }

  return legacyCopy(text);
}
