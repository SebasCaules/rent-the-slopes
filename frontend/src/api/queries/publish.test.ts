// `buildFormData` — test unitario puro (sin red/MSW): construir el `FormData` del
// multipart de `POST /products` no depende del transporte. Se testea acá en aislamiento
// porque enviar un `File`/`Blob` real a través de `fetch`/axios interceptado por MSW en
// este entorno (jsdom + Node) se cuelga leyendo el body binario — limitación conocida de
// la combinación jsdom-File/MSW/undici, no un bug de esta función. El comportamiento de
// red en sí (envío del multipart, extracción del id de `Location`/`X-Rent-Slopes-Resource-Id`)
// se cubre en `routes/publish/PublishPage.test.tsx` con handlers que no leen el body.
import { describe, expect, it } from 'vitest';
import { buildFormData } from './publish';
import type { CreateProductPayload } from './publish';

function makePayload(overrides: Partial<CreateProductPayload> = {}): CreateProductPayload {
  return {
    title: 'Skis Rossignol',
    description: 'Skis en buen estado.',
    price: '45',
    currency: 'USD',
    locationId: '1',
    category: 'SKIS',
    gender: 'UNISEX',
    condition: 'GOOD',
    acceptsCash: true,
    acceptsBankTransfer: false,
    selectedSpotIds: [1],
    newSpots: [],
    specialPrices: [],
    images: [new File(['binary'], 'ski.jpg', { type: 'image/jpeg' })],
    ...overrides,
  };
}

describe('buildFormData', () => {
  it('appends every scalar field with the exact backend field names', () => {
    const form = buildFormData(makePayload());

    expect(form.get('title')).toBe('Skis Rossignol');
    expect(form.get('description')).toBe('Skis en buen estado.');
    expect(form.get('price')).toBe('45');
    expect(form.get('currency')).toBe('USD');
    expect(form.get('locationId')).toBe('1');
    expect(form.get('category')).toBe('SKIS');
    expect(form.get('gender')).toBe('UNISEX');
    expect(form.get('condition')).toBe('GOOD');
    expect(form.get('acceptsCash')).toBe('true');
    expect(form.get('acceptsBankTransfer')).toBe('false');
  });

  it('omits brand/size when not provided (never sends an empty string)', () => {
    const form = buildFormData(makePayload({ brand: undefined, size: undefined }));

    expect(form.get('brand')).toBeNull();
    expect(form.get('size')).toBeNull();
  });

  it('includes brand/size when provided', () => {
    const form = buildFormData(makePayload({ brand: 'Rossignol', size: 'M', category: 'JACKET' }));

    expect(form.get('brand')).toBe('Rossignol');
    expect(form.get('size')).toBe('M');
  });

  it('appends selectedSpotIds as repeated entries', () => {
    const form = buildFormData(makePayload({ selectedSpotIds: [1, 2, 3] }));

    expect(form.getAll('selectedSpotIds')).toEqual(['1', '2', '3']);
  });

  it('appends newSpots as indexed dot-path fields, matching the ErrorDto.field convention', () => {
    const form = buildFormData(
      makePayload({
        newSpots: [
          { description: 'Depósito centro', availabilityFrom: '09:00:00', availabilityTo: '18:00:00' },
          { description: 'Local norte', availabilityFrom: '10:00:00', availabilityTo: '19:00:00' },
        ],
      }),
    );

    expect(form.get('newSpots[0].description')).toBe('Depósito centro');
    expect(form.get('newSpots[0].availabilityFrom')).toBe('09:00:00');
    expect(form.get('newSpots[0].availabilityTo')).toBe('18:00:00');
    expect(form.get('newSpots[1].description')).toBe('Local norte');
  });

  it('appends specialPrices as indexed dot-path fields (priceFrom/priceTo/amount)', () => {
    const form = buildFormData(
      makePayload({
        specialPrices: [{ priceFrom: '2026-08-01', priceTo: '2026-08-05', amount: '60' }],
      }),
    );

    expect(form.get('specialPrices[0].priceFrom')).toBe('2026-08-01');
    expect(form.get('specialPrices[0].priceTo')).toBe('2026-08-05');
    expect(form.get('specialPrices[0].amount')).toBe('60');
  });

  it('appends every image under the repeated "images" field', () => {
    const files = [
      new File(['a'], 'a.jpg', { type: 'image/jpeg' }),
      new File(['b'], 'b.png', { type: 'image/png' }),
    ];
    const form = buildFormData(makePayload({ images: files }));

    const images = form.getAll('images') as File[];
    expect(images.map((f) => f.name)).toEqual(['a.jpg', 'b.png']);
  });
});
