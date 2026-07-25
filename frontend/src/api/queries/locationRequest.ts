// `/locations/request` — S-F1.13 (`04 V2 §8`, `05 §S-F1.13`).
//
// `POST /locations {city, region}` (`04 §2 D-09`, `01 §5 Ola 3`): el backend
// fuerza `status:"PENDING"` para un caller USER — el body de un usuario común
// solo lleva `city`/`region` (los campos `slug`/`status` son ADMIN-only,
// `00 §9`, cubiertos por el alta directa de `/admin/locations`, fuera de
// alcance acá). El form (`RequestLocationPage`) sigue mostrando las etiquetas
// legacy `cityName`/`countryRegion` (paridad con `RequestLocationForm.java`),
// pero el body que viaja por HTTP usa los nombres definitivos del contrato —
// el mapeo pasa por acá.
import { useMutation } from '@tanstack/react-query';
import { client } from '../client';

export interface RequestLocationBody {
  city: string;
  region: string;
}

/** `POST /locations` — `201 Created` en éxito; `400 ErrorDto[]` (campos `city`/`region`) o `409` (duplicado, sin `field`) en error — parseados por el caller con `parseApiErrors`/`fieldError`/`generalError` (`api/queries/users.ts`). */
export function useRequestLocation() {
  return useMutation({
    mutationFn: (body: RequestLocationBody) => client.post('/locations', body),
  });
}
