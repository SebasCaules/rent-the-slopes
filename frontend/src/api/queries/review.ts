// `POST /rents/{id}/reviews` — S-F2.4 (`04 V4 §4`, `05 §S-F2.4`).
//
// CONSOLIDATED (recovery note): this module used to duplicate its own `RentManageDto` +
// `useRent` + a client-side `isReviewEligible(rent)` derivation (rentId/rentStatus/product.title
// field names, guessing eligibility from `rentStatus === 'RETURNED' && !review link`). That
// duplicate predates S-F2.3 landing its own `api/queries/rentManage.ts` with the REAL,
// already-integrated contract (`id`/`status`/`providerFullName`/`canReview` — no nested
// `product`, `productId` only per R15) — `RentManagePage`/`RentReviewPage` both consume that
// single module now. `canReview` there is SERVER-COMPUTED and embedded (mirrors `stale`/
// `missingPublishPrerequisites` elsewhere): the redirect-if-ineligible guard reads
// `rent.canReview` directly, never re-derives it from `status`/`_links.review` here.
//
// What's left in THIS module is only the write side of the review screen: the mutation that
// submits `POST /rents/{id}/reviews` (plural, `00 §9`: "la review es entidad fuerte, propia de
// una renta") with the rating/comment/imageIds body, `201 Created` + `Location: /reviews/{id}`,
// no response body (R9) — the caller navigates away on success rather than reading a return
// value. Photos are a 2-step upload (`00 §9`): each `File` goes through `POST /images`
// (`api/queries/users.ts#usePostImage`) first; only the resulting numeric ids travel here.
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { client } from '../client';
import { rentManageQueryKey } from './rentManage';

export interface CreateReviewBody {
  rating: number;
  comment?: string;
  /** Ids from the 2-step upload (`usePostImage` per file) — omitted entirely when there are no photos. */
  imageIds?: number[];
}

/**
 * `POST /rents/{id}/reviews` (plural) -> `201 Created` + `Location: /reviews/{id}`, no body (R9).
 * On success, invalidates the shared `RentManageDto` cache (`rentManageQueryKey`) so a
 * back-navigation to `/rents/:rentId` sees `canReview: false` + `_links.review` present instead
 * of a stale cached hit — the same rent resource `RentManagePage` reads.
 */
export function useCreateReview(rentId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (body: CreateReviewBody): Promise<void> => {
      await client.post(`/rents/${rentId}/reviews`, body);
    },
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: rentManageQueryKey(rentId) });
    },
  });
}
