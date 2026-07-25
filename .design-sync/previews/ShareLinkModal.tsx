import type { ReactNode } from 'react';
import { ShareLinkModal } from 'rts-design-system';

const noop = () => {};

/* Preview-only stage: gives `position: fixed` a containing block so the dialog
   renders inside the card instead of escaping to the viewport. */
const Stage = ({ children, height = 560 }: { children: ReactNode; height?: number }) => (
  <div
    style={{
      transform: 'translateZ(0)',
      position: 'relative',
      height,
      width: '100%',
      overflow: 'hidden',
      borderRadius: '1rem',
    }}
  >
    {children}
  </div>
);

export const CompartirPublicacion = () => (
  <Stage>
    <ShareLinkModal
      open
      onClose={noop}
      shareUrl="https://renttheslopes.com/products/42"
      onCopy={noop}
    />
  </Stage>
);
