import { FilterCheckbox } from 'rts-design-system';

export const Estados = () => (
  <div style={{ display: 'flex', flexDirection: 'column', gap: '0.5rem', maxWidth: 280 }}>
    <FilterCheckbox text="Esquís" name="category" value="SKIS" checked onChange={() => {}} />
    <FilterCheckbox text="Snowboard" name="category" value="SNOWBOARD" checked={false} onChange={() => {}} />
    <FilterCheckbox text="Cascos" name="category" value="HELMETS" disabled />
  </div>
);
