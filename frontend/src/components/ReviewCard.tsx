// ReviewCard — S-F1.3 (`04 V1 §3`). Markup 1:1 con `webapp/.../WEB-INF/tags/review-card.tag`
// (clases `review-card*`, `review-star*`). El DTO REST (`api/queries/reviews.ts`) no embebe la
// identidad del reviewer (solo `reviewerId`, evita N+1/acoplar agregados) — `authorName` es
// opcional y la fila de autor simplemente no se renderiza cuando no llega resuelta, en vez de
// inventar un fetch extra por review. `rating` se muestra tal cual (entero 1-5, sin redondeo —
// mismo comportamiento que `${review.rating}` en el tag).
import { cx } from '../lib/cx';

export interface ReviewCardProps {
  /** Reviewer display name, ya resuelto; si no llega, la fila de autor no se renderiza. */
  authorName?: string;
  /** Fecha ya formateada (`pawfn:fmtDate` en el tag → `dd/MM/yyyy`). */
  createdAtText: string;
  rating: number;
  comment?: string;
  photoUrls?: string[];
  reply?: string;
  /** Fecha de la respuesta, ya formateada. */
  replyCreatedAtText?: string;
  /** aria-label del bloque de rating; default = i18n `manage.review.footer.rating.aria`. */
  ratingAriaText?: (score: number) => string;
  /** Label "Respuesta del propietario"; default = i18n `manage.review.reply.label`. */
  replyLabel?: string;
  /** "Respondida el {0}"; default = i18n `manage.review.reply.posted`. */
  replyPostedText?: (date: string) => string;
  /** alt de cada foto; default = i18n `reviews.photo.alt`. */
  photoAltText?: (index: number) => string;
  onPhotoClick?: (index: number) => void;
  className?: string;
}

/** Read-only review card: author/date + star rating, optional comment, optional photo grid (opens a lightbox via `onPhotoClick`) and optional provider reply. */
export function ReviewCard({
  authorName,
  createdAtText,
  rating,
  comment,
  photoUrls = [],
  reply,
  replyCreatedAtText,
  ratingAriaText = (score) => `${score} de 5`,
  replyLabel = 'Respuesta del propietario',
  replyPostedText = (date) => `Respondida el ${date}`,
  photoAltText = () => 'Foto de la reseña',
  onPhotoClick,
  className,
}: ReviewCardProps) {
  return (
    <div className={cx('review-card', className)}>
      <div className="review-card__header">
        <div className="review-card__meta">
          {authorName ? <span className="review-card__author">{authorName}</span> : null}
          <span className="review-card__date">{createdAtText}</span>
        </div>
        <div className="review-card__rating" role="img" aria-label={ratingAriaText(rating)}>
          <span className="review-card__rating-score" aria-hidden="true">
            {rating}
            <span className="review-card__rating-max">/5</span>
          </span>
          <div className="review-card__stars" aria-hidden="true">
            {[1, 2, 3, 4, 5].map((star) => (
              <i
                key={star}
                className={cx(
                  'bi',
                  star <= rating ? 'bi-star-fill' : 'bi-star',
                  'review-star',
                  star <= rating ? 'review-star--filled' : 'review-star--empty',
                )}
              />
            ))}
          </div>
        </div>
      </div>

      {comment ? <p className="review-card__comment">{comment}</p> : null}

      {photoUrls.length > 0 ? (
        <div className="review-card__photos">
          {photoUrls.map((url, index) => (
            <button
              key={index}
              type="button"
              className="review-card__photo-btn"
              aria-label={photoAltText(index)}
              onClick={() => onPhotoClick?.(index)}
            >
              <img src={url} className="review-card__photo" loading="lazy" alt={photoAltText(index)} />
            </button>
          ))}
        </div>
      ) : null}

      {reply ? (
        <div className="review-card__reply">
          <span className="review-card__reply-label">
            <i className="bi bi-reply-fill" aria-hidden="true" />
            {replyLabel}
          </span>
          <p className="review-card__reply-text">{reply}</p>
          {replyCreatedAtText ? (
            <span className="review-card__reply-date">{replyPostedText(replyCreatedAtText)}</span>
          ) : null}
        </div>
      ) : null}
    </div>
  );
}
