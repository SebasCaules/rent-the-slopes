export interface PageLoadingProps {
  text: string;
  className?: string;
}

/**
 * Shared loading placeholder for detail/edit pages while their initial query is in flight.
 * Standardizes the `section-secondary` + `container` + `<p>` markup repeated across ~15
 * routes (see DS-11), and adds `role="status"` + `aria-busy` for screen readers.
 */
export function PageLoading({ text, className }: PageLoadingProps) {
  const sectionClassName = className ? `section-secondary ${className}` : 'section-secondary';

  return (
    <section className={sectionClassName} role="status" aria-busy="true">
      <div className="container">
        <p>{text}</p>
      </div>
    </section>
  );
}
