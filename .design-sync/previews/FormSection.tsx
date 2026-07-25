import { FormSection, TextInput } from 'rts-design-system';

export const DatosDelEquipo = () => (
  <div style={{ maxWidth: 640 }}>
    <FormSection
      title="Datos del equipo"
      description="Contanos qué estás alquilando para que aparezca en el catálogo."
    >
      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '1rem' }}>
        <TextInput
          id="pv-fs-title"
          label="Título"
          placeholder="Ej: Esquís Rossignol Experience 82"
          required
        />
        <TextInput
          id="pv-fs-brand"
          label="Marca y modelo"
          placeholder="Ej: Rossignol Experience 82 Ti"
        />
      </div>
    </FormSection>
  </div>
);
