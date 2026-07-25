import { cx } from '../lib/cx';

export interface BackLinkProps {
  /** Visible link text. */
  text: string;
  /** Destination URL. */
  href: string;
  id?: string;
  className?: string;
}

/** "Back to…" navigation link: an anchor styled as a small outline button with a left-arrow icon. */
export function BackLink({ text, href, id, className }: BackLinkProps) {
  return (
    <a href={href} className={cx('btn btn-custom btn-outline-custom btn-sm-custom back-link', className)} id={id}>
      <i className="bi bi-arrow-left" aria-hidden="true" />
      {text}
    </a>
  );
}
