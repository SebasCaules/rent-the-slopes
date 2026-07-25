import { SearchBar } from 'rts-design-system';

export const ConBusqueda = () => (
  <div style={{ maxWidth: 560 }}>
    <SearchBar
      action="#"
      searchValue="esquís rossignol"
      placeholder="Buscá equipo de nieve"
      buttonText="Buscar"
      onSubmit={(e) => e.preventDefault()}
      onChange={() => {}}
    />
  </div>
);

export const Vacia = () => (
  <div style={{ maxWidth: 560 }}>
    <SearchBar
      action="#"
      placeholder="Buscá equipo de nieve"
      buttonText="Buscar"
      onSubmit={(e) => e.preventDefault()}
    />
  </div>
);
