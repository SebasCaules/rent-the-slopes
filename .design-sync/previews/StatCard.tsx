import { StatCard } from 'rts-design-system';

export const FilaDeEstadisticas = () => (
  <div style={{ display: 'flex', gap: '1rem', flexWrap: 'wrap', alignItems: 'stretch' }}>
    <StatCard icon="bi-eye" value="1.240" label="Vistas" />
    <StatCard icon="bi-calendar-check" value="37" label="Reservas" hint="Últimos 30 días" />
    <StatCard
      icon="bi-cash-coin"
      value="185.500"
      label="Ingresos (AR$)"
      explanation="Total facturado por reservas completadas de esta publicación"
    />
  </div>
);
