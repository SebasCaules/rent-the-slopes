// BackLink — port §3 (`ola 0`). Adaptado del port (`.design-sync/rts-react/src/components/BackLink.tsx`)
// con el delta D-b (`_ANEXO-reconciliacion-port.md §2`): agrega la prop `to` para navegación interna
// vía React Router `<Link>` — el patrón "Volver a…" de la app es siempre interno, así que `to` es el
// caso común; `href` queda para un destino externo (o legacy) con `<a>` plano. `text` sigue sin default
// hardcodeado (D-a no aplica — el caller siempre pasa el string ya resuelto).
import { Link } from 'react-router-dom';
import { cx } from '../lib/cx';

export interface BackLinkProps {
  /** Visible link text. */
  text: string;
  /** Internal app route. When set, renders a React Router `<Link>` — use for in-app "volver a…" navigation (the common case). Takes precedence over `href` when both are set. */
  to?: string;
  /** External (or legacy) URL. When set (and `to` is not), renders a plain `<a>`. */
  href?: string;
  id?: string;
  className?: string;
}

/**
 * "Back to…" navigation link: an anchor styled as a small outline button with a left-arrow icon.
 * Renders a React Router `<Link>` when `to` is given, a plain `<a>` when only `href` is given.
 */
export function BackLink({ text, to, href, id, className }: BackLinkProps) {
  const classes = cx('btn btn-custom btn-outline-custom btn-sm-custom back-link', className);
  const content = (
    <>
      <i className="bi bi-arrow-left" aria-hidden="true" />
      {text}
    </>
  );

  if (to) {
    return (
      <Link to={to} className={classes} id={id}>
        {content}
      </Link>
    );
  }

  return (
    <a href={href} className={classes} id={id}>
      {content}
    </a>
  );
}
