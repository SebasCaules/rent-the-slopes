import { cx } from '../lib/cx';
import { FilterPanel } from './FilterPanel';

/** One dashboard status tab (the JSP resolved the label via `dashboard.{i18nPrefix}.tab.{slug}`). */
export interface RentTab {
  slug: string;
  /** Resolved tab label. */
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
  /** Panel heading (i18n `dashboard.sidebar.title`). */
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
                onClick={(e) => {
                  if (!tabHref) e.preventDefault();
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
