import type { ReactNode } from 'react';
import { cx } from '../lib/cx';
import { BackLink } from './BackLink';
import { H1 } from './H1';

export interface PageHeaderProps {
  /** Resolved page title. */
  title: string;
  /** Replaces (not merges) the title's default classes `publish-hero__title mb-2`. */
  titleClassName?: string;
  /** Resolved description text below the title. */
  subtitle?: string;
  /** Replaces (not merges) the subtitle's default class `page-header__subtitle`. */
  subtitleClassName?: string;
  /** Fully-formatted count string (e.g. "5 productos encontrados"), rendered below the subtitle as small grey text. */
  countText?: string;
  /** When set, renders a BackLink above the header. */
  backHref?: string;
  /** BackLink label (required whenever backHref is given). */
  backText?: string;
  /** Extra classes composed onto the outer header (e.g. "admin-header", "dashboard-header"). */
  className?: string;
  /** Right-aligned action slot in the title row (e.g. a "+ Publicar" button). */
  children?: ReactNode;
}

/** Canonical page header: optional back-link + title row with right-aligned action slot + optional subtitle and count line. */
export function PageHeader({
  title,
  titleClassName,
  subtitle,
  subtitleClassName,
  countText,
  backHref,
  backText,
  className,
  children,
}: PageHeaderProps) {
  return (
    <>
      {backHref ? <BackLink href={backHref} text={backText ?? ''} className="mb-3" /> : null}
      <header className={cx('page-header', className)}>
        <div className="page-header__title-row d-flex justify-content-between align-items-center">
          <H1 className={titleClassName ?? 'publish-hero__title mb-2'} text={title} />
          {children}
        </div>
        {subtitle ? <p className={subtitleClassName ?? 'page-header__subtitle'}>{subtitle}</p> : null}
        {countText ? <p className="page-header__count">{countText}</p> : null}
      </header>
    </>
  );
}
