// ProductImagesSection — S-F1.0. Adaptado 1:1 del port
// `.design-sync/rts-react/src/components/ProductImagesSection.tsx`
// (`_ANEXO-reconciliacion-port.md` §3, delta estándar §2 — sin props de link/i18n
// hardcodeadas que perder acá, el componente ya las recibía todas como props). Único
// agregado sobre el port: los 4 props `dragHandlersFor`/`isDragging`/`isDragOver` para
// engancharse al reorder de `useProductImageEditor` (fix J-3) — reemplaza el
// drag-and-drop que antes vivía inline en `edit-images.js`/`upload-handler.js`. Sin
// esos props el grid sigue siendo puramente presentacional (igual que el port).
import type { DragEventHandler } from 'react';
import { cx } from '../lib/cx';
import { FormSection } from './FormSection';
import { ImageUpload } from './ImageUpload';

export interface ProductImagesSectionProps {
  /** Section heading. */
  title: string;
  /** Section description under the title. */
  description: string;
  /** Hint line inside the dropzone (e.g. max image count). */
  hintText: string;
  /**
   * Preview image URLs, in display order. When present (non-empty) the preview grid
   * renders visible (`display: grid`) with one card per image — thumb, drag handle,
   * file name, remove button and a "Portada" badge on the first card — instead of the
   * empty `.image-preview-grid.is-hidden` div. The parent typically builds this array
   * from `useProductImageEditor`'s `entries` (ObjectURL for `new`, resolved image URL
   * for `existing`).
   */
  previewImages?: string[];
  /** Called with the selected files when the user picks images in the dropzone. */
  onFilesSelected?: (files: File[]) => void;
  /** Called with the card index when a preview's remove button is clicked. */
  onRemovePreview?: (index: number) => void;
  /** Dropzone title (default: i18n `form.section.images.drag`). */
  dragText?: string;
  /** Dropzone link-styled CTA (default: i18n `form.section.images.browse`). */
  browseText?: string;
  /** Dropzone formats line (default: i18n `form.section.images.formats`). */
  formatsText?: string;
  /** Dropzone selection-summary line (default: i18n `imageUpload.none`). Screen must pass a translated value — the component has no Spanish fallback. */
  summaryText?: string;
  /** First-card badge text (default: i18n `publishForm.image.coverBadge`). */
  coverBadgeText?: string;
  /** Drag-handle accessible label (default: i18n `publishForm.image.dragToReorder`). */
  dragToReorderLabel?: string;
  /** Remove-button accessible label (default: i18n `publishForm.image.remove`). */
  removeImageLabel?: string;
  /** File-size validation message (e.g. from `useProductImageEditor`'s `oversizedMb`, already formatted by the caller). */
  error?: string;
  /**
   * Drag-and-drop reorder wiring — pass `dragHandlers` from `useProductImageEditor` to
   * make the grid orderable (replaces `edit-images.js`/`upload-handler.js`). Omit to
   * keep the grid purely presentational.
   */
  dragHandlersFor?: (index: number) => {
    draggable: boolean;
    onDragStart: DragEventHandler<HTMLElement>;
    onDragEnd: DragEventHandler<HTMLElement>;
    onDragOver: DragEventHandler<HTMLElement>;
    onDragLeave: DragEventHandler<HTMLElement>;
    onDrop: DragEventHandler<HTMLElement>;
  };
  isDragging?: (index: number) => boolean;
  isDragOver?: (index: number) => boolean;
}

/** Last path segment of a preview URL, shown as the card's file name (the JS used `file.name`). */
function previewName(url: string): string {
  const clean = url.split('?')[0].split('#')[0];
  const last = clean.substring(clean.lastIndexOf('/') + 1);
  return last || url;
}

/** Product-images form section: titled `.publish-section` wrapping the image dropzone and the drag-to-reorder preview grid with cover badge. */
export function ProductImagesSection({
  title,
  description,
  hintText,
  previewImages,
  onFilesSelected,
  onRemovePreview,
  dragText = 'Arrastrá imágenes aquí o',
  browseText = 'navegá',
  formatsText = 'PNG, JPG hasta 10MB',
  summaryText,
  coverBadgeText = 'Portada',
  dragToReorderLabel = 'Arrastrar para reordenar',
  removeImageLabel = 'Eliminar imagen',
  error,
  dragHandlersFor,
  isDragging,
  isDragOver,
}: ProductImagesSectionProps) {
  const hasPreviews = !!previewImages && previewImages.length > 0;

  return (
    <FormSection title={title} description={description}>
      <ImageUpload
        id="product-images"
        title={dragText}
        ctaText={browseText}
        description={formatsText}
        hintText={hintText}
        error={error}
        summaryText={summaryText}
        onFilesSelected={onFilesSelected}
      />
      {hasPreviews ? (
        // The wiring JS (upload-handler.js) showed the grid with an inline display:grid;
        // the class itself only defines the columns.
        <div className="image-preview-grid" style={{ display: 'grid' }}>
          {previewImages.map((src, index) => {
            const name = previewName(src);
            const dragProps = dragHandlersFor?.(index);
            return (
              <div
                key={`${src}-${index}`}
                className={cx(
                  'image-preview-card',
                  isDragging?.(index) && 'image-preview-card--dragging',
                  isDragOver?.(index) && 'image-preview-card--dragover',
                )}
                {...dragProps}
              >
                <div className="image-preview-card__thumb-wrap">
                  <img className="image-preview-card__thumb" src={src} alt={name} />
                  {index === 0 && (
                    <span className="image-preview-card__badge">{coverBadgeText}</span>
                  )}
                </div>
                <div className="image-preview-card__footer">
                  <span className="image-preview-card__handle" aria-label={dragToReorderLabel}>
                    <i className="bi bi-grip-vertical" aria-hidden="true" />
                  </span>
                  <span className="image-preview-card__name" title={name}>
                    {name}
                  </span>
                  <button
                    type="button"
                    className="image-preview-card__delete"
                    aria-label={removeImageLabel}
                    onClick={() => onRemovePreview?.(index)}
                  >
                    <i className="bi bi-x-lg" aria-hidden="true" />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      ) : (
        <div className="image-preview-grid is-hidden" />
      )}
    </FormSection>
  );
}
