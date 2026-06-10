package ar.edu.itba.paw.models;

public final class Pagination {

    private Pagination() {
        // utility class — not instantiable
    }

    /** Última página válida (1-based). Total 0 ⇒ 1 (nunca 0, para no producir offset negativo). */
    public static int lastPage(final long totalCount, final int pageSize) {
        return totalCount == 0L ? 1 : (int) Math.ceil((double) totalCount / pageSize);
    }

    /** Clampea la página pedida a [1, lastPage]. */
    public static int clamp(final int requestedPage, final long totalCount, final int pageSize) {
        return Math.min(Math.max(requestedPage, 1), lastPage(totalCount, pageSize));
    }
}
