// ImageUpload — port §3 (`ola 0`). Copiado 1:1 desde
// `.design-sync/rts-react/src/components/ImageUpload.tsx`. Sin props de link (D-b no
// aplica); `summaryText` mantiene su default en español como fallback de prop (D-a: la
// pantalla que lo use pasa `t('imageUpload.none')`, el componente no llama
// `useTranslation`). Sin estado propio — es un dropzone controlado por callback
// (`onFilesSelected`); el preview/remove de imágenes ya seleccionadas vive en
// `ProductImagesSection` (otro componente del port, ola 1), no acá.
import type { ChangeEvent } from 'react';
import { cx } from '../lib/cx';

export interface ImageUploadProps {
  /** Id of the hidden file input (and `htmlFor` of the shell label); default "publish-images". */
  id?: string;
  /** Main title line inside the dropzone. */
  title: string;
  description?: string;
  /** Link-styled call-to-action appended to the title (`.publish-upload__link`). */
  ctaText?: string;
  hintText?: string;
  /** Accepted MIME types; default "image/png,image/jpeg". */
  accept?: string;
  /** Default true (same as the tag: `multiple="${multiple ne false}"`). */
  multiple?: boolean;
  /** Renders the CTA on its own line (`<br/>`) instead of inline after the title. */
  ctaNewLine?: boolean;
  /** Validation message; adds `--error` to the shell and renders `.publish-field__error--upload`. */
  error?: string;
  /** Selection summary line; default = i18n `imageUpload.none`. */
  summaryText?: string;
  onFilesSelected?: (files: File[]) => void;
}

/** Image dropzone of the publish/review forms: dashed `.publish-upload-shell` with an invisible file input, upload icon, title + CTA link, hint and selection summary. */
export function ImageUpload({
  id = 'publish-images',
  title,
  description,
  ctaText,
  hintText,
  accept = 'image/png,image/jpeg',
  multiple = true,
  ctaNewLine,
  error,
  summaryText = 'No seleccionaste imágenes todavía.',
  onFilesSelected,
}: ImageUploadProps) {
  const handleChange = (e: ChangeEvent<HTMLInputElement>) => {
    onFilesSelected?.(Array.from(e.target.files ?? []));
  };

  return (
    <div className="publish-field">
      <div className={cx('publish-upload-shell', error && 'publish-upload-shell--error')}>
        <label className="publish-upload" htmlFor={id}>
          <input
            id={id}
            type="file"
            className={cx('publish-upload__input', error && 'publish-upload__input--error')}
            accept={accept}
            multiple={multiple}
            onChange={handleChange}
          />

          <span className="publish-upload__icon" aria-hidden="true">
            <i className="bi bi-upload" />
          </span>

          <span className="text text-h4 publish-upload__title">
            {title}
            {ctaText !== undefined && (
              <>
                {ctaNewLine ? <br /> : ' '}
                <span className="publish-upload__link">{ctaText}</span>
              </>
            )}
          </span>

          {description !== undefined && (
            <span className="text text-body text-color-slate-600 publish-upload__description">
              {description}
            </span>
          )}

          {hintText !== undefined && (
            <span className="text text-meta text-color-slate-500 publish-upload__hint">
              {hintText}
            </span>
          )}

          <span className="text text-meta text-color-slate-600 publish-upload__summary">
            {summaryText}
          </span>
        </label>
      </div>
      {error && <p className="publish-field__error publish-field__error--upload">{error}</p>}
    </div>
  );
}
