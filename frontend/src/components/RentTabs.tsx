// RentTabs — port §3 (`ola 2`). Copiado 1:1 desde
// `.design-sync/rts-react/src/components/RentTabs.tsx` (`_ANEXO-reconciliacion-port.md §3`:
// fila RentTabs tiene "no" en la columna de adaptador — ya expone `title` con default y
// `tabHref` como función opcional, sin gap de i18n ni de links que resolver).
//
// Envuelve FilterPanel (mismo patrón sticky-sidebar que el resto de los filtros) con una lista
// de tabs de estado + badge de conteo. `selectedTab`/`tabs` llegan resueltos por el caller
// (dashboard de reservas via `useSearchParams` — el estado del tab vive en la URL, no acá).
// Sin `<Link>` de React Router: a diferencia de `AdminTabs` (que navega entre rutas /admin/*
// distintas), acá el cambio de tab es un cambio de query param dentro de la MISMA ruta, así que
// el caller controla la navegación con `onSelect` (setSearchParams) y `tabHref` es solo para que
// el link sea inspeccionable/compartible (right-click → abrir en pestaña nueva, middle-click,
// copiar). El `onClick` solo intercepta el click izquierdo SIN modificadores (mismo chequeo que
// `useLinkClickHandler` de react-router-dom): así el `href` real sigue funcionando para
// middle-click/ctrl+click/cmd+click (el navegador nunca llega a este handler para middle-click —
// dispara `auxclick`— y para ctrl/cmd/shift+click sí dispara `click` pero acá se deja pasar el
// default en vez de forzar la navegación SPA). Antes, con `tabHref` seteado, el click izquierdo
// simple NO se interceptaba (`if (!tabHref) e.preventDefault()`) y el browser hacía un full
// reload de la misma ruta — bug (`S-14`).
import type { MouseEvent } from 'react';
import { cx } from '../lib/cx';
import { FilterPanel } from './FilterPanel';

/** One dashboard status tab (the JSP resolved the label via `dashboard.{i18nPrefix}.tab.{slug}`). */
export interface RentTab {
  slug: string;
  /** Resolved tab label — the caller passes `t(...)`. */
  label: string;
  /** Rent count shown in the badge; 0 renders the badge in its "empty" style. */
  count: number;
}

export interface RentTabsProps {
  tabs: RentTab[];
  /** Slug of the active tab. */
  selectedTab: string;
  /** Builds each tab's href (the tag appended `?filter={slug}` to its baseHref). Defaults to "#". */
  tabHref?: (slug: string) => string;
  /** Called with the clicked tab's slug (page-level loading feedback lived outside the tag's markup). */
  onSelect?: (slug: string) => void;
  /** Panel heading; default is the Spanish i18n value of `dashboard.sidebar.title`. */
  title?: string;
}

/** Sticky sidebar of rent-status tabs for the dashboards: a FilterPanel wrapping links with count badges. */
export function RentTabs({
  tabs,
  selectedTab,
  tabHref,
  onSelect,
  title = 'Estado de las reservas',
}: RentTabsProps) {
  return (
    <FilterPanel sticky title={title}>
      <ul className="paw-tab-list" role="tablist">
        {tabs.map((tab) => {
          const isActive = tab.slug === selectedTab;
          return (
            <li key={tab.slug}>
              <a
                href={tabHref ? tabHref(tab.slug) : '#'}
                className={cx('paw-tab', isActive && 'paw-tab--active')}
                role="tab"
                aria-selected={isActive}
                onClick={(e: MouseEvent<HTMLAnchorElement>) => {
                  const isModified = e.metaKey || e.ctrlKey || e.shiftKey || e.altKey;
                  if (e.button === 0 && !isModified) {
                    e.preventDefault();
                  }
                  onSelect?.(tab.slug);
                }}
              >
                <span className="paw-tab__label">{tab.label}</span>
                <span className={cx('paw-tab__badge', tab.count === 0 && 'paw-tab__badge--empty')}>
                  {tab.count}
                </span>
              </a>
            </li>
          );
        })}
      </ul>
    </FilterPanel>
  );
}
