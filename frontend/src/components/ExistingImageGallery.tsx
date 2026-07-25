// ExistingImageGallery — S-F1.7 (`04 V3 §3`, `05 §S-F1.7`). NUEVO: variante de
// `ProductImagesSection` para `/products/:id/edit` (y potencialmente
// `/products/:id/replicate`) SIN el badge "Portada". `product-details-fields.tag`'s
// `.publish-section` con el dropzone (`ImageUpload`) + el grid reordenable por drag
// (`useProductImageEditor` de `S-F1.0`) es prácticamente 1:1 con `ProductImagesSection`
// (`components/ProductImagesSection.tsx`) — la única diferencia deliberada es la
// ausencia del badge de portada en la primera card.
//
// Por qué un componente nuevo en vez de una prop en `ProductImagesSection`: el legacy
// real de esta pantalla es `edit-images.js` (reorder/remove de imágenes YA persistidas),
// un script DISTINTO de `upload-handler.js` (el que sí tiene `showCoverBadge`, ver
// `useProductImageEditor.ts`). `edit-images.js` nunca implementó cover/portada — no es
// "la misma UI con el flag apagado", es una UI que conceptualmente no tiene portada
// (`04 §3` "Paridad no obvia": "no replicar el badge en ExistingImageGallery"). El
// backend confirma la ausencia de bandera de portada: `EditProductController` arma
// `buildPublishFormConfigJson(false, false)` (showCoverBadge=false) para esta pantalla.
//
// A diferencia del legacy (dos grids DOM separados: uno para imágenes existentes vía
// `edit-images.js`, otro para archivos nuevos vía `upload-handler.js`), acá se unifica
// TODO en una sola lista reordenable (`useProductImageEditor` ya fue diseñado para
// unificar ambos scripts, ver su docstring) — un único grid con imágenes existentes y
// nuevas mezcladas, cada card reordenable por drag, sin distinción visual de "portada".
import type { DragEventHandler } from 'react';
import { cx } from '../lib/cx';
import { FormSection } from './FormSection';
import { ImageUpload } from './ImageUpload';

export interface ExistingImageGalleryProps {
  /** Section heading (e.g. i18n `editProduct.images.title`). */
  title: string;
  /** Section description under the title. */
  description?: string;
  /** Hint line inside the dropzone (e.g. max image count). */
  hintText?: string;
  /**
   * Preview image URLs, in display order. When present (non-empty) the preview grid
   * renders one card per image — thumb, drag handle, file name, remove button — NO
   * "Portada" badge (the deliberate delta vs. `ProductImagesSection`). The parent
   * typically builds this array from `useProductImageEditor`'s `entries` (ObjectURL for
   * `new`, resolved image URL for `existing`).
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
  /** Drag-handle accessible label (default: i18n `publishForm.image.dragToReorder`). */
  dragToReorderLabel?: string;
  /** Remove-button accessible label (default: i18n `publishForm.image.remove`). */
  removeImageLabel?: string;
  /** File-size / @AtLeastOneImage validation message. */
  error?: string;
  /**
   * Drag-and-drop reorder wiring — pass `dragHandlers` from `useProductImageEditor` to
   * make the grid orderable (replaces `edit-images.js`/`upload-handler.js`).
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

/**
 * Unified, reorderable image gallery for `/products/:id/edit`: dropzone to add new
 * photos + a single drag-to-reorder preview grid mixing already-persisted images and
 * freshly-picked files. Same shape as `ProductImagesSection` but WITHOUT the cover
 * badge (see file header).
 */
export function ExistingImageGallery({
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
  dragToReorderLabel = 'Arrastrar para reordenar',
  removeImageLabel = 'Eliminar imagen',
  error,
  dragHandlersFor,
  isDragging,
  isDragOver,
}: ExistingImageGalleryProps) {
  const hasPreviews = !!previewImages && previewImages.length > 0;

  return (
    <FormSection title={title} description={description}>
      <ImageUpload
        id="edit-product-images"
        title={dragText}
        ctaText={browseText}
        description={formatsText}
        hintText={hintText}
        summaryText={summaryText}
        onFilesSelected={onFilesSelected}
      />
      {hasPreviews ? (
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
      {error && <p className="publish-field__error publish-field__error--upload">{error}</p>}
    </FormSection>
  );
}
