import { EmptyState } from 'rts-design-system';

export const Completo = () => (
  <div style={{ maxWidth: 640 }}>
    <EmptyState
      icon="bi-snow2"
      title="Todavía no tenés equipos publicados"
      description="Publicá tu primer equipo de nieve y empezá a generar ingresos alquilándolo a otros esquiadores."
      ctaText="Publicar equipo"
      ctaHref="#"
    />
  </div>
);

export const Compacto = () => (
  <div style={{ maxWidth: 640 }}>
    <EmptyState
      compact
      icon="bi-heart"
      title="Sin favoritos por ahora"
      description="Guardá publicaciones con el corazón para encontrarlas rápido acá."
    />
  </div>
);
