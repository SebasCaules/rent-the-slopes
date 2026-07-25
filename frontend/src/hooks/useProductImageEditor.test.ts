import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { act, cleanup, renderHook } from '@testing-library/react';
import type { DragEvent } from 'react';
import { useProductImageEditor } from './useProductImageEditor';

afterEach(() => {
  cleanup();
});

function makeFile(name: string, sizeBytes = 1024): File {
  const file = new File([new Uint8Array(sizeBytes)], name, { type: 'image/png' });
  return file;
}

describe('useProductImageEditor', () => {
  beforeEach(() => {
    // jsdom doesn't implement createObjectURL/revokeObjectURL — stub them directly
    // on the real URL constructor (the hook never calls `new URL(...)`, only these
    // two static members).
    (URL as unknown as { createObjectURL: (f: File) => string }).createObjectURL = vi.fn(
      () => `blob:mock-${Math.random()}`,
    );
    (URL as unknown as { revokeObjectURL: (u: string) => void }).revokeObjectURL = vi.fn();
  });

  it('seeds entries from initialImageIds, in order', () => {
    const { result } = renderHook(() => useProductImageEditor({ initialImageIds: [10, 20, 30] }));

    expect(result.current.entries).toEqual([
      { kind: 'existing', id: 10 },
      { kind: 'existing', id: 20 },
      { kind: 'existing', id: 30 },
    ]);
    expect(result.current.existingImageOrder).toEqual([10, 20, 30]);
    expect(result.current.newFiles).toEqual([]);
  });

  it('appends newly-added files after existing ones, in selection order', () => {
    const { result } = renderHook(() => useProductImageEditor({ initialImageIds: [1] }));
    const fileA = makeFile('a.png');
    const fileB = makeFile('b.png');

    act(() => {
      result.current.addFiles([fileA, fileB]);
    });

    expect(result.current.entries).toEqual([
      { kind: 'existing', id: 1 },
      { kind: 'new', file: fileA },
      { kind: 'new', file: fileB },
    ]);
    expect(result.current.newFiles).toEqual([fileA, fileB]);
  });

  it('deduplicates a file already selected (same name/size/lastModified)', () => {
    const { result } = renderHook(() => useProductImageEditor());
    const fileA = makeFile('a.png');

    act(() => {
      result.current.addFiles([fileA]);
    });
    act(() => {
      result.current.addFiles([fileA]);
    });

    expect(result.current.entries).toHaveLength(1);
  });

  it('drops files above maxSizeMb and reports oversizedMb', () => {
    const { result } = renderHook(() => useProductImageEditor({ maxSizeMb: 1 }));
    const tooBig = makeFile('big.png', 2 * 1024 * 1024);

    act(() => {
      result.current.addFiles([tooBig]);
    });

    expect(result.current.entries).toEqual([]);
    expect(result.current.oversizedMb).toBe(1);
  });

  it('clears the size error via clearSizeError', () => {
    const { result } = renderHook(() => useProductImageEditor({ maxSizeMb: 1 }));
    const tooBig = makeFile('big.png', 2 * 1024 * 1024);

    act(() => {
      result.current.addFiles([tooBig]);
    });
    expect(result.current.oversizedMb).toBe(1);

    act(() => {
      result.current.clearSizeError();
    });
    expect(result.current.oversizedMb).toBeNull();
  });

  it('stops adding files once maxFiles is reached', () => {
    const { result } = renderHook(() => useProductImageEditor({ maxFiles: 2, initialImageIds: [1] }));
    const fileA = makeFile('a.png');
    const fileB = makeFile('b.png');

    act(() => {
      result.current.addFiles([fileA, fileB]);
    });

    expect(result.current.entries).toEqual([
      { kind: 'existing', id: 1 },
      { kind: 'new', file: fileA },
    ]);
  });

  it('reorders entries with moveTo, mixing existing and new kinds', () => {
    const { result } = renderHook(() => useProductImageEditor({ initialImageIds: [1, 2] }));
    const fileA = makeFile('a.png');

    act(() => {
      result.current.addFiles([fileA]);
    });
    act(() => {
      result.current.moveTo(2, 0);
    });

    expect(result.current.entries).toEqual([
      { kind: 'new', file: fileA },
      { kind: 'existing', id: 1 },
      { kind: 'existing', id: 2 },
    ]);
  });

  it('removes an entry at the given index', () => {
    const { result } = renderHook(() => useProductImageEditor({ initialImageIds: [1, 2, 3] }));

    act(() => {
      result.current.removeAt(1);
    });

    expect(result.current.existingImageOrder).toEqual([1, 3]);
  });

  it('tracks drag state through dragHandlers and clears it after drop', () => {
    const { result } = renderHook(() => useProductImageEditor({ initialImageIds: [1, 2] }));

    const dragEvent = { preventDefault: vi.fn(), dataTransfer: {} } as unknown as DragEvent<HTMLElement>;

    act(() => {
      result.current.dragHandlers(0).onDragStart(dragEvent);
    });
    expect(result.current.isDragging(0)).toBe(true);

    act(() => {
      result.current.dragHandlers(1).onDragOver(dragEvent);
    });
    expect(result.current.isDragOver(1)).toBe(true);

    act(() => {
      result.current.dragHandlers(1).onDrop(dragEvent);
    });

    expect(result.current.existingImageOrder).toEqual([2, 1]);
    expect(result.current.isDragging(0)).toBe(false);
    expect(result.current.isDragOver(1)).toBe(false);
  });
});
