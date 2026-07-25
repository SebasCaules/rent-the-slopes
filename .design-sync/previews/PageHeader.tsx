import { Button, PageHeader } from 'rts-design-system';

export const Completo = () => (
  <PageHeader
    title="Mis publicaciones"
    subtitle="Gestioná tus equipos de nieve en alquiler"
    countText="12 productos encontrados"
    backHref="#"
    backText="Volver al inicio"
  >
    <Button text="Publicar equipo" iconClass="bi-plus-lg" />
  </PageHeader>
);
