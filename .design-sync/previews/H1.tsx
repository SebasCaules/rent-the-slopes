import { H1 } from 'rts-design-system';

export const Simple = () => <H1 text="Catálogo de equipos de nieve" />;

export const ConColor = () => <H1 text="Bienvenido de nuevo, Martín" color="prussian-blue" />;

// `text-h1--hero` is white-on-accent (color: var(--color-text-on-accent)), so it only
// reads on the accent hero band it was designed for — never on the plain page surface.
export const VarianteHero = () => (
  <div
    style={{
      maxWidth: 640,
      background: 'var(--color-accent)',
      borderRadius: 12,
      padding: '2.25rem 2rem',
    }}
  >
    <H1 text="Alquilá el mejor equipo para tu próxima bajada" variant="hero" />
  </div>
);

export const ConChildren = () => (
  <div style={{ maxWidth: 640 }}>
    <H1>
      Esquís y tablas en <span style={{ whiteSpace: 'nowrap' }}>Cerro Catedral</span>
    </H1>
  </div>
);
