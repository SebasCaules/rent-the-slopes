import { Button } from 'rts-design-system';

export const Variantes = () => (
  <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.75rem', alignItems: 'center' }}>
    <Button text="Reservar ahora" variant="primary" />
    <Button text="Ver detalle" variant="secondary" />
    <Button text="Compartir" variant="outline" />
    <Button text="Eliminar" variant="danger" />
    <Button text="Rechazar" variant="danger-soft" />
    <Button text="Aceptar" variant="success" />
    <Button text="Confirmar pago" variant="success-soft" />
  </div>
);

export const Tamanos = () => (
  <div style={{ display: 'flex', gap: '0.75rem', alignItems: 'center' }}>
    <Button text="Chico" size="sm" />
    <Button text="Mediano" size="md" />
    <Button text="Grande" size="lg" />
  </div>
);

export const ConIcono = () => (
  <div style={{ display: 'flex', gap: '0.75rem', alignItems: 'center' }}>
    <Button text="Publicar equipo" iconClass="bi-plus-lg" />
    <Button text="Filtrar" variant="outline" iconClass="bi-sliders" size="sm" />
    <Button text="Favorito" variant="secondary" iconClass="bi-heart" />
  </div>
);

export const Deshabilitado = () => (
  <div style={{ display: 'flex', gap: '0.75rem', alignItems: 'center' }}>
    <Button text="Reservar ahora" disabled />
    <Button text="Aceptar" variant="success" disabled />
  </div>
);

export const ComoLink = () => <Button text="Ir al catálogo" href="#" variant="outline" iconClass="bi-arrow-right" />;
