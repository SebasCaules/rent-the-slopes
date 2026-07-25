import { FilterCheckbox, FilterPanel, FilterSection } from 'rts-design-system';

export const ColumnaDeFiltros = () => (
  <div style={{ maxWidth: 320 }}>
    <FilterPanel title="Filtros">
      <FilterSection title="Categoría" sectionId="pv-fp-categoria" expanded>
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.5rem' }}>
          <FilterCheckbox text="Esquís" name="category" value="SKIS" checked onChange={() => {}} />
          <FilterCheckbox text="Snowboard" name="category" value="SNOWBOARD" checked={false} onChange={() => {}} />
          <FilterCheckbox text="Botas" name="category" value="BOOTS" checked={false} onChange={() => {}} />
        </div>
      </FilterSection>
      <FilterSection title="Talle" sectionId="pv-fp-talle">
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.5rem' }}>
          <FilterCheckbox text="S" name="size" value="S" checked={false} onChange={() => {}} />
          <FilterCheckbox text="M" name="size" value="M" checked={false} onChange={() => {}} />
          <FilterCheckbox text="L" name="size" value="L" checked={false} onChange={() => {}} />
        </div>
      </FilterSection>
    </FilterPanel>
  </div>
);
