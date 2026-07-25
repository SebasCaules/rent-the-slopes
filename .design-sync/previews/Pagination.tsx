import { Pagination } from 'rts-design-system';

export const PocasPaginas = () => (
  <Pagination currentPage={2} totalPages={5} pageHref={() => '#'} onPageChange={() => {}} />
);

export const ConElipsis = () => (
  <Pagination currentPage={9} totalPages={20} pageHref={() => '#'} onPageChange={() => {}} />
);
