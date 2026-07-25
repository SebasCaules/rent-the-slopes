import { ImageUpload } from 'rts-design-system';

export const Vacio = () => (
  <div style={{ maxWidth: 520 }}>
    <ImageUpload
      id="pv-upload"
      title="Arrastrá tus fotos acá"
      ctaText="o buscalas"
      description="Mostrá el estado real del equipo: cantos, base y fijaciones."
      hintText="Hasta 5 imágenes PNG o JPEG, máximo 10 MB cada una."
      summaryText="Ninguna imagen seleccionada"
    />
  </div>
);

export const ConError = () => (
  <div style={{ maxWidth: 520 }}>
    <ImageUpload
      id="pv-upload-err"
      title="Arrastrá tus fotos acá"
      ctaText="o buscalas en tu equipo"
      ctaNewLine
      hintText="Hasta 5 imágenes PNG o JPEG, máximo 10 MB cada una."
      summaryText="Ninguna imagen seleccionada"
      error="Tenés que subir al menos una foto del equipo."
    />
  </div>
);
