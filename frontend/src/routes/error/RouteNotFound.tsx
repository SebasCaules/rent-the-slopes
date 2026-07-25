// Wrapper fino sobre `ErrorPage` para el catch-all de React Router — una ruta
// de NAVEGACIÓN cliente inexistente (S-E.4, caso (a) de `ErrorPage.tsx`).
// No confundir con el catch-all de servlet de `S-E.1` (ese sirve `index.html`
// para que React Router decida) ni con un 404 de una llamada de datos (esos
// renderizan `<ErrorPage code={...}/>` directo desde el componente que hizo
// el fetch, sin pasar por este wrapper).
import { ErrorPage } from '../../components/ErrorPage';

export function RouteNotFound() {
  return <ErrorPage code={404} />;
}
