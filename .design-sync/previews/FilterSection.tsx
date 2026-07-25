import { FilterCheckbox, FilterSection } from 'rts-design-system';

export const Expandida = () => (
  <div style={{ maxWidth: 300 }}>
    <FilterSection title="Categoría" sectionId="pv-categoria" expanded>
      <div style={{ display: 'flex', flexDirection: 'column', gap: '0.5rem' }}>
        <FilterCheckbox text="Esquís" name="category" value="SKIS" checked onChange={() => {}} />
        <FilterCheckbox text="Snowboard" name="category" value="SNOWBOARD" checked={false} onChange={() => {}} />
        <FilterCheckbox text="Botas" name="category" value="BOOTS" checked={false} onChange={() => {}} />
        <FilterCheckbox text="Cascos" name="category" value="HELMETS" checked={false} onChange={() => {}} />
      </div>
    </FilterSection>
  </div>
);
