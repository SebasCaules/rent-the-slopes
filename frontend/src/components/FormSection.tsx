// FormSection — port §3 (`ola 0`). Copiado 1:1 desde
// `.design-sync/rts-react/src/components/FormSection.tsx`. `title`/`description` son
// required/optional sin default hardcodeado — D-a no aplica; sin props de link.
import type { ReactNode } from 'react';
import { cx } from '../lib/cx';

export interface FormSectionProps {
  /** Section heading. */
  title: string;
  /** Optional description rendered under the title. */
  description?: string;
  /** Extra classes merged onto the section root. */
  className?: string;
  /** Extra classes merged onto the body wrapper (after `publish-section__body`). */
  bodyClass?: string;
  /** Section content (form fields). */
  children?: ReactNode;
}

/** Titled form section over `.publish-section.surface-card`: header with title + optional description, and a body slot for fields. */
export function FormSection({ title, description, className, bodyClass, children }: FormSectionProps) {
  return (
    <section className={cx('publish-section surface-card', className)}>
      <header className="publish-section__header">
        <h2 className="text text-h3 publish-section__title">{title}</h2>
        {description ? (
          <p className="text text-body text-color-slate-600 publish-section__description">
            {description}
          </p>
        ) : null}
      </header>

      <div className={cx('publish-section__body', bodyClass)}>{children}</div>
    </section>
  );
}
