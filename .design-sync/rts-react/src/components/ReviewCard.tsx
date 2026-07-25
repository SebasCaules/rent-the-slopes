import { cx } from '../lib/cx';

/** Minimal review shape the card reads (fields only — no domain entity). */
export interface ReviewData {
  reviewerName: string;
  reviewerSurname: string;
  /** Pre-formatted creation date (the JSP used `pawfn:fmtDate`, e.g. "24/07/2026"). */
  dateText: string;
  /** 1..5. */
  rating: number;
  comment?: string;
  photoUrls?: string[];
  reply?: string;
  /** Pre-formatted reply date (same `pawfn:fmtDate` format). */
  replyDateText?: string;
}

export interface ReviewCardProps {
  review: ReviewData;
  className?: string;
  /** Photo thumbnail click (the JSP delegated to an external lightbox script). */
  onPhotoClick?: (index: number) => void;
  /** Alt/aria-label for review photos; default = i18n `reviews.photo.alt` interpolated with the reviewer name. */
  photoAlt?: string;
  /** aria-label of the rating block; default = i18n `manage.review.footer.rating.aria` ("{rating} de 5"). */
  ratingAriaLabel?: string;
  /** Reply header label; default = i18n `manage.review.reply.label`. */
  replyLabel?: string;
  /** Reply footer text; default = i18n `manage.review.reply.posted` interpolated with `replyDateText`. */
  replyPostedText?: string;
}

const STARS = [1, 2, 3, 4, 5];

/** Review card: reviewer + date header, numeric rating with 5 stars, optional comment, photo grid and provider reply. */
export function ReviewCard({
  review,
  className,
  onPhotoClick,
  photoAlt = `Foto de la reseña de ${review.reviewerName}`,
  ratingAriaLabel = `${review.rating} de 5`,
  replyLabel = 'Respuesta del propietario',
  replyPostedText = `Respondida el ${review.replyDateText ?? ''}`,
}: ReviewCardProps) {
  return (
    <div className={cx('review-card', className)}>
      <div className="review-card__header">
        <div className="review-card__meta">
          <span className="review-card__author">
            {review.reviewerName}&nbsp;{review.reviewerSurname}
          </span>
          <span className="review-card__date">{review.dateText}</span>
        </div>
        <div className="review-card__rating" role="img" aria-label={ratingAriaLabel}>
          <span className="review-card__rating-score" aria-hidden="true">
            {review.rating}
            <span className="review-card__rating-max">/5</span>
          </span>
          <div className="review-card__stars" aria-hidden="true">
            {STARS.map((star) => (
              <i
                key={star}
                className={cx(
                  'bi',
                  star <= review.rating ? 'bi-star-fill' : 'bi-star',
                  'review-star',
                  star <= review.rating ? 'review-star--filled' : 'review-star--empty',
                )}
              />
            ))}
          </div>
        </div>
      </div>

      {review.comment ? <p className="review-card__comment">{review.comment}</p> : null}

      {review.photoUrls && review.photoUrls.length > 0 ? (
        <div className="review-card__photos">
          {review.photoUrls.map((url, index) => (
            <button
              key={index}
              type="button"
              className="review-card__photo-btn"
              aria-label={photoAlt}
              onClick={() => onPhotoClick?.(index)}
            >
              <img src={url} className="review-card__photo" loading="lazy" alt={photoAlt} />
            </button>
          ))}
        </div>
      ) : null}

      {review.reply ? (
        <div className="review-card__reply">
          <span className="review-card__reply-label">
            <i className="bi bi-reply-fill" aria-hidden="true" />
            {replyLabel}
          </span>
          <p className="review-card__reply-text">{review.reply}</p>
          <span className="review-card__reply-date">{replyPostedText}</span>
        </div>
      ) : null}
    </div>
  );
}
