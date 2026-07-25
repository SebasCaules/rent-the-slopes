// StarRatingInput — NUEVO, S-F2.4 (`04 V4 §4`). No está en el catálogo de `03` — es
// específico de `RentReviewPage` (`rent/review.jsp`'s `.review-constellation`).
//
// Markup/clases 1:1 con `webapp/src/main/webapp/css/reviews.css` (`.review-constellation*`,
// `.review-input-stars*`): 5 `<input type="radio">` nativos (accesibles, navegables por
// teclado) + un readout de texto ("Excelente"/"Buena"/etc.) que seguí al valor bajo el mouse
// mientras se previsualiza y vuelve al valor confirmado al salir.
//
// DOM en orden descendente (5,4,3,2,1), radio+label INTERCALADOS por estrella (mismo orden
// que el JSP: `c:forEach i=1..5` con `value = 6 - i`), sobre un contenedor
// `flex-direction: row-reverse` (`.review-input-stars`): visualmente la estrella más a la
// izquierda vale 1, la de más a la derecha vale 5. El "relleno hasta la estrella elegida"
// (todas las estrellas <= al valor con foco/hover/checked se pintan) es 100% CSS —
// `reviews.css` lo resuelve con `:checked ~ label` / `:hover ~ label` (general-sibling
// combinator), que solo funciona si cada radio está inmediatamente antes de su label y las
// 5 parejas se intercalan en este orden exacto; separar "todos los radios" de "todos los
// labels" en dos loops rompe el combinator (todo label quedaría después de todo radio, así
// que cualquier radio marcado pintaría las 5 estrellas). React solo aporta el estado que la
// cascada CSS no puede: el readout de texto y las clases `is-previewing`/`is-set`/
// `is-rating-N` del wrapper, más el pulso `is-sparkle` al confirmar.
//
// El "sparkle pulse" (`.is-sparkle`) de `review-form.js` se replica con un estado que se
// limpia solo a los 700ms (duración de `rv-sparkle`), sin necesitar el reflow manual
// (`void label.offsetWidth`) del script legacy — React ya vuelve a montar la clase en un
// render nuevo cada vez que se selecciona una estrella distinta.
import { Fragment, useEffect, useState } from 'react';
import { cx } from '../lib/cx';

const STAR_VALUES = [5, 4, 3, 2, 1] as const;
const SPARKLE_DURATION_MS = 700;

export type StarValue = 1 | 2 | 3 | 4 | 5;

export interface StarRatingInputProps {
  /** Prefix for each radio's `id` (`${idPrefix}${value}`, e.g. "star5"); also the `name` of the radio group. Default "rating". */
  idPrefix?: string;
  /** Confirmed value (1-5); `null` when nothing is selected yet. */
  value: number | null;
  onChange: (value: StarValue) => void;
  /** Label above the stars (`reviews.form.rating.label`). */
  label: string;
  /** Hint under the label, also used as `aria-labelledby` target for the star group (`reviews.form.rating.prompt`). */
  promptText: string;
  /** Localized word per rating, used BOTH as each star's accessible name and as the live readout text below the stars (`reviews.form.rating.1`..`5`). */
  starLabels: Record<StarValue, string>;
  /** Validation message (e.g. server 400 on `field=rating`, or the client-side "pick a rating" guard). */
  error?: string;
}

/** 5-star rating input with a live hover readout — the "review constellation" of `rent/review.jsp`. */
export function StarRatingInput({
  idPrefix = 'rating',
  value,
  onChange,
  label,
  promptText,
  starLabels,
  error,
}: StarRatingInputProps) {
  const [hoverValue, setHoverValue] = useState<number | null>(null);
  const [sparkleValue, setSparkleValue] = useState<number | null>(null);

  useEffect(() => {
    if (sparkleValue == null) return undefined;
    const timer = window.setTimeout(() => setSparkleValue(null), SPARKLE_DURATION_MS);
    return () => window.clearTimeout(timer);
  }, [sparkleValue]);

  const displayed = hoverValue ?? value;
  const promptId = `${idPrefix}-prompt`;

  function select(v: StarValue): void {
    onChange(v);
    setSparkleValue(v);
  }

  return (
    <div className="review-card-form__section">
      <label className="review-card-form__label" htmlFor={`${idPrefix}5`}>
        {label}
      </label>
      <p className="review-card-form__hint" id={promptId}>
        {promptText}
      </p>

      <div
        className={cx(
          'review-constellation',
          hoverValue != null && 'is-previewing',
          value != null && 'is-set',
          displayed != null && `is-rating-${displayed}`,
        )}
        data-rating-feedback
      >
        <div className="review-constellation__sky">
          <div className="review-constellation__stars review-input-stars" role="group" aria-labelledby={promptId}>
            {STAR_VALUES.map((v) => (
              <Fragment key={v}>
                <input
                  type="radio"
                  id={`${idPrefix}${v}`}
                  name={idPrefix}
                  className="review-input-stars__radio"
                  value={v}
                  checked={value === v}
                  onChange={() => select(v as StarValue)}
                  onFocus={() => setHoverValue(v)}
                  onBlur={() => setHoverValue(null)}
                />
                <label
                  htmlFor={`${idPrefix}${v}`}
                  className={cx(
                    'review-input-stars__label review-constellation__star',
                    sparkleValue === v && 'is-sparkle',
                  )}
                  data-rating={v}
                  aria-label={starLabels[v as StarValue]}
                  onMouseEnter={() => setHoverValue(v)}
                  onMouseLeave={() => setHoverValue(null)}
                >
                  <i className="bi bi-star-fill" aria-hidden="true" />
                </label>
              </Fragment>
            ))}
          </div>
        </div>
        <span className="review-constellation__readout" data-rating-readout>
          {([1, 2, 3, 4, 5] as const).map((v) => (
            <span key={v} hidden={displayed !== v}>
              {starLabels[v]}
            </span>
          ))}
        </span>
      </div>

      {error && <p className="publish-field__error">{error}</p>}
    </div>
  );
}
