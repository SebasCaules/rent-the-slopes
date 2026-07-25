import { ProductDetailsFields } from 'rts-design-system';

const ubicaciones = [
  { value: '1', label: 'Bariloche' },
  { value: '2', label: 'Las Leñas' },
  { value: '3', label: 'Chapelco' },
];

const categorias = [
  { value: 'SKIS', label: 'Esquís' },
  { value: 'SNOWBOARD', label: 'Snowboard' },
  { value: 'BOOTS', label: 'Botas' },
  { value: 'HELMETS', label: 'Cascos' },
];

const talles = [
  { value: 'S_160', label: '160 cm' },
  { value: 'S_165', label: '165 cm' },
  { value: 'S_170', label: '170 cm' },
  { value: 'S_175', label: '175 cm' },
];

const generos = [
  { value: 'UNISEX', label: 'Unisex' },
  { value: 'MEN', label: 'Hombre' },
  { value: 'WOMEN', label: 'Mujer' },
];

const condiciones = [
  { value: 'NEW', label: 'Nuevo' },
  { value: 'LIKE_NEW', label: 'Como nuevo' },
  { value: 'GOOD', label: 'Bueno' },
  { value: 'FAIR', label: 'Aceptable' },
];

const monedas = [
  { value: 'ARS', label: 'Peso argentino (AR$)' },
  { value: 'USD', label: 'Dólar (US$)' },
  { value: 'EUR', label: 'Euro (€)' },
];

export const FormularioDePublicacion = () => (
  <ProductDetailsFields
    basics={{
      title: { value: 'Esquís Rossignol Experience 80 Carbon', onChange: () => {} },
      description: {
        value:
          'Esquís all-mountain ideales para pista y nieve compactada. Vienen con fijaciones Look Xpress 11 reguladas y encerado reciente. Se entregan con funda de transporte.',
        onChange: () => {},
      },
      location: { options: ubicaciones, value: '1', onChange: () => {} },
      category: { options: categorias, value: 'SKIS', onChange: () => {} },
      brand: { value: 'Rossignol', onChange: () => {} },
      size: { options: talles, value: 'S_170', onChange: () => {} },
      gender: { options: generos, value: 'UNISEX', onChange: () => {} },
      condition: { options: condiciones, value: 'LIKE_NEW', onChange: () => {} },
      locationRequestHref: '#',
    }}
    pricing={{
      price: { value: '18500', onChange: () => {} },
      currency: { options: monedas, value: 'ARS', onChange: () => {} },
      specialPrices: [{ from: '2026-07-18', to: '2026-07-31', amount: '24000' }],
      onAddSpecialPrice: () => {},
      onRemoveSpecialPrice: () => {},
      onSpecialPriceChange: () => {},
    }}
    payment={{
      acceptsCash: true,
      acceptsBankTransfer: true,
      providerHasCbu: true,
      profileHref: '#',
      onAcceptsCashChange: () => {},
      onAcceptsBankTransferChange: () => {},
    }}
    pickupSpots={{
      catalog: [
        {
          id: 7,
          description: 'Lobby del Hotel Catedral, Bariloche',
          availabilityFrom: '09:00',
          availabilityTo: '18:00',
        },
      ],
      selectedSpotIds: [7],
      onToggleSpot: () => {},
      newSpots: [
        {
          description: 'Base del cerro Catedral, junto a la boletería',
          availabilityFrom: '08:30',
          availabilityTo: '17:00',
        },
      ],
      onNewSpotChange: () => {},
      onAddNewSpot: () => {},
      onRemoveNewSpot: () => {},
      profileHref: '#',
    }}
  />
);
