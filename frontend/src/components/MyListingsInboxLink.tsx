// MyListingsInboxLink — NEW, ad-hoc component called out by `04 V3 §1` ("no está
// en el catálogo de componentes"): persistent secondary link from `/my-listings`
// to the moderation inbox (`/my-listings/reports`), with an optional count badge.
// 1:1 markup with `my-listings/products.jsp`'s inline `<a class="my-listings-inbox-link">`.
import { Link } from 'react-router-dom';

export interface MyListingsInboxLinkProps {
  /** Internal route to the moderation inbox (`/my-listings/reports`). */
  to: string;
  /** Resolved link label. */
  label: string;
  /** Number of reports awaiting a provider response; the badge renders only when > 0. */
  count?: number;
}

/** Icon + label + conditional count badge, linking to the moderation-requests inbox. */
export function MyListingsInboxLink({ to, label, count }: MyListingsInboxLinkProps) {
  return (
    <Link to={to} className="my-listings-inbox-link">
      <i className="bi bi-chat-left-dots" aria-hidden="true" />
      <span>{label}</span>
      {count != null && count > 0 ? <span className="my-listings-inbox-link__count">{count}</span> : null}
    </Link>
  );
}
