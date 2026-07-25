import { RentTabs } from 'rts-design-system';

const TABS = [
  { slug: 'pending', label: 'Pendientes', count: 3 },
  { slug: 'active', label: 'En curso', count: 1 },
  { slug: 'finished', label: 'Finalizadas', count: 0 },
];

export const PanelDeReservas = () => (
  <div style={{ maxWidth: 320 }}>
    <RentTabs tabs={TABS} selectedTab="pending" tabHref={() => '#'} onSelect={() => {}} />
  </div>
);
