import { ExpandableText } from 'rts-design-system';

const RESENA_LARGA = `Alquilé estos esquís Rossignol para una semana en Cerro Catedral y superaron todas mis expectativas. Federico, el dueño, me esperó puntual en la base del cerro con el equipo recién encerado y los cantos afilados; hasta me prestó una funda para el traslado en micro.

Las fijaciones estaban calibradas para mi peso y nivel, algo que en los locales de la base nunca me revisan con tanto cuidado. El segundo día nevó 40 cm y los esquís flotaron perfecto en la nieve polvo del sector La Laguna; sobre pista dura también respondieron firmes en los giros cortos.

La devolución fue igual de simple: nos encontramos en el mismo punto de retiro, revisó el equipo en cinco minutos y me devolvió el depósito en el momento. Sin dudas vuelvo a alquilar con él la próxima temporada, y a mitad de precio de lo que cobra cualquier local del centro.`;

const RESENA_CORTA = 'Equipo impecable y entrega puntual en la base del cerro. Repito la próxima temporada.';

export const RecortadoATresLineas = () => (
  <div style={{ maxWidth: 480 }}>
    <ExpandableText id="pv-resena-3" lines="3" text={RESENA_LARGA} />
  </div>
);

export const RecortadoACincoLineas = () => (
  <div style={{ maxWidth: 480 }}>
    <ExpandableText id="pv-resena-5" lines="5" text={RESENA_LARGA} />
  </div>
);

export const SinRecorte = () => (
  <div style={{ maxWidth: 480 }}>
    <ExpandableText id="pv-resena-corta" lines="3" text={RESENA_CORTA} />
  </div>
);
