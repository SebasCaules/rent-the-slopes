// useProductImageEditor — S-F1.0. NUEVO hook (fix J-3, `05-execution-runbook.md`
// S-F1.0): unifica `assets/js/edit-images.js` (reorder/remove de imágenes YA
// persistidas, drag-and-drop sobre ids) y `assets/js/upload-handler.js` (selección de
// archivos nuevos, dedupe, límite de tamaño/cantidad, preview con ObjectURL,
// drag-and-drop sobre `File`) en una sola pieza de estado controlada por React —
// reemplaza ambos scripts. Cada entrada de la lista es o bien un `File` recién
// seleccionado o bien el id de una imagen ya persistida (`ProductImagesSection`, el
// componente de vista, consume `previews` para pintar el grid; ver su prop
// `previewImages`).
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import type { DragEvent } from 'react';

/** Default max total images (MAX in upload-handler.js). */
const DEFAULT_MAX_FILES = 7;
/** Default max size per new file, in MB (MAX_SIZE_MB in upload-handler.js). */
const DEFAULT_MAX_SIZE_MB = 10;

/** One entry of the unified, orderable image list: either an existing (persisted) image id, or a newly-picked file. */
export type ProductImageEntry =
  | { kind: 'existing'; id: number | string }
  | { kind: 'new'; file: File };

export interface UseProductImageEditorOptions {
  /** Existing image ids already attached to the product, in display order (edit mode). Read once on mount. */
  initialImageIds?: Array<number | string>;
  /** Max total images allowed (existing + new combined); default 7 (upload-handler.js `MAX`). */
  maxFiles?: number;
  /** Max size per new file in MB; default 10 (upload-handler.js `MAX_SIZE_MB`). */
  maxSizeMb?: number;
}

/** Same fileKey dedupe rule as upload-handler.js: name + size + lastModified. */
function fileKey(f: File): string {
  return `${f.name}|${f.size}|${f.lastModified}`;
}

/**
 * Reorderable image list shared by publish/edit/replicate product forms: unifies the
 * "existing image ids" grid (edit-images.js) and the "newly-picked files" dropzone
 * (upload-handler.js) into one array of `ProductImageEntry`, one drag-and-drop
 * implementation, and one size/count guard.
 */
export function useProductImageEditor({
  initialImageIds,
  maxFiles = DEFAULT_MAX_FILES,
  maxSizeMb = DEFAULT_MAX_SIZE_MB,
}: UseProductImageEditorOptions = {}) {
  const [entries, setEntries] = useState<ProductImageEntry[]>(
    () => (initialImageIds ?? []).map((id) => ({ kind: 'existing', id }) as const),
  );
  /** Non-null right after an `addFiles` call that dropped at least one oversized file (upload-handler.js `sizeError`). */
  const [oversizedMb, setOversizedMb] = useState<number | null>(null);
  const [dragIndex, setDragIndex] = useState<number | null>(null);
  const [dragOverIndex, setDragOverIndex] = useState<number | null>(null);

  const maxSizeBytes = maxSizeMb * 1024 * 1024;

  // ObjectURLs for `new` entries: created lazily, revoked once the underlying File
  // leaves `entries` (removed, or the whole editor unmounts) — mirrors
  // `URL.createObjectURL`/`URL.revokeObjectURL` pairing in upload-handler.js.
  const objectUrlsRef = useRef<Map<File, string>>(new Map());

  useEffect(() => {
    const urls = objectUrlsRef.current;
    const liveFiles = new Set(entries.filter((e) => e.kind === 'new').map((e) => e.file));
    for (const [file, url] of urls) {
      if (!liveFiles.has(file)) {
        URL.revokeObjectURL(url);
        urls.delete(file);
      }
    }
  }, [entries]);

  useEffect(() => {
    // Revoke every remaining ObjectURL on unmount.
    const urls = objectUrlsRef.current;
    return () => {
      urls.forEach((url) => URL.revokeObjectURL(url));
      urls.clear();
    };
  }, []);

  const previewUrlFor = useCallback((file: File): string => {
    const urls = objectUrlsRef.current;
    let url = urls.get(file);
    if (!url) {
      url = URL.createObjectURL(file);
      urls.set(file, url);
    }
    return url;
  }, []);

  const addFiles = useCallback(
    (files: File[]) => {
      setEntries((prev) => {
        const existingKeys = new Set(
          prev.filter((e): e is Extract<ProductImageEntry, { kind: 'new' }> => e.kind === 'new').map((e) => fileKey(e.file)),
        );
        let sawOversized = false;
        const next = [...prev];
        for (const file of files) {
          if (file.size > maxSizeBytes) {
            sawOversized = true;
            continue;
          }
          if (next.length >= maxFiles) {
            continue;
          }
          const key = fileKey(file);
          if (existingKeys.has(key)) {
            continue;
          }
          existingKeys.add(key);
          next.push({ kind: 'new', file });
        }
        setOversizedMb(sawOversized ? maxSizeMb : null);
        return next;
      });
    },
    [maxFiles, maxSizeBytes, maxSizeMb],
  );

  const removeAt = useCallback((index: number) => {
    setEntries((prev) => prev.filter((_, i) => i !== index));
  }, []);

  const moveTo = useCallback((fromIndex: number, toIndex: number) => {
    if (fromIndex === toIndex) return;
    setEntries((prev) => {
      const next = [...prev];
      const [moved] = next.splice(fromIndex, 1);
      next.splice(toIndex, 0, moved);
      return next;
    });
  }, []);

  const clearSizeError = useCallback(() => setOversizedMb(null), []);

  /** Drag-and-drop handlers to spread onto the preview card rendered at `index` (same interaction as both legacy scripts: `dragstart`/`dragend`/`dragover`/`dragleave`/`drop`). */
  const dragHandlers = useCallback(
    (index: number) => ({
      draggable: true as const,
      onDragStart: (e: DragEvent<HTMLElement>) => {
        setDragIndex(index);
        e.dataTransfer.effectAllowed = 'move';
      },
      onDragEnd: () => {
        setDragIndex(null);
        setDragOverIndex(null);
      },
      onDragOver: (e: DragEvent<HTMLElement>) => {
        e.preventDefault();
        e.dataTransfer.dropEffect = 'move';
        if (dragIndex !== null && dragIndex !== index) {
          setDragOverIndex(index);
        }
      },
      onDragLeave: () => {
        setDragOverIndex((current) => (current === index ? null : current));
      },
      onDrop: (e: DragEvent<HTMLElement>) => {
        e.preventDefault();
        if (dragIndex !== null) {
          moveTo(dragIndex, index);
        }
        setDragIndex(null);
        setDragOverIndex(null);
      },
    }),
    [dragIndex, moveTo],
  );

  /** Existing image ids, in current order — for the `existingImageOrder[i]` payload. */
  const existingImageOrder = useMemo(
    () => entries.filter((e): e is Extract<ProductImageEntry, { kind: 'existing' }> => e.kind === 'existing').map((e) => e.id),
    [entries],
  );

  /** New files, in current order — for the multipart-upload payload. */
  const newFiles = useMemo(
    () => entries.filter((e): e is Extract<ProductImageEntry, { kind: 'new' }> => e.kind === 'new').map((e) => e.file),
    [entries],
  );

  return {
    entries,
    addFiles,
    removeAt,
    moveTo,
    /** Non-null (the configured limit, in MB) right after `addFiles` dropped an oversized file; caller formats the message (i18n `imageUpload.sizeError`, `{0}` = this value). */
    oversizedMb,
    clearSizeError,
    dragHandlers,
    isDragging: (index: number) => dragIndex === index,
    isDragOver: (index: number) => dragOverIndex === index,
    previewUrlFor,
    existingImageOrder,
    newFiles,
    maxFiles,
    maxSizeMb,
  };
}

export type UseProductImageEditorResult = ReturnType<typeof useProductImageEditor>;
