// `/reviews?productId=&page=` — S-F1.3 (`04 V1 §3`, Ola 2 filtro por query param). Paginado
// (`Link` + `X-Total-Count`), público. La identidad del reviewer NO viaja en el DTO (solo
// `reviewerId`, `00 §9` evita embeber datos de otro agregado) — `ReviewCard` renderiza sin
// nombre de autor cuando no se le pasa uno resuelto; no se hace un fetch por reviewer acá.
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';

export interface ReviewDto {
  id: number;
  rentId: number;
  productId: number;
  reviewerId: number;
  rating: number;
  comment: string;
  createdAt: string;
  /** Omitted until the provider replies. */
  reply?: string;
  /** Omitted until the provider replies. */
  replyCreatedAt?: string;
  photoIds: number[];
  _links: {
    self: { href: string };
    rent: { href: string };
    product: { href: string };
  };
}

export interface ReviewsPageResult {
  content: ReviewDto[];
  links: Record<string, string>;
  totalCount: number;
}

export function reviewsQueryKey(productId: number | null, page: number): readonly unknown[] {
  return ['reviews', productId, page];
}

export function useProductReviews(productId: number | null, page: number) {
  return useQuery({
    queryKey: reviewsQueryKey(productId, page),
    queryFn: async (): Promise<ReviewsPageResult> => {
      const res = await client.get<ReviewDto[]>('/reviews', {
        params: { productId, page },
      });
      const totalCountHeader = res.headers['x-total-count'];
      return {
        content: res.data,
        links: parseLinkHeader(res.headers.link),
        totalCount: totalCountHeader != null ? Number(totalCountHeader) : res.data.length,
      };
    },
    enabled: productId != null,
    placeholderData: keepPreviousData,
  });
}
