package ar.edu.itba.paw.models;

import java.util.Collections;
import java.util.List;

public class Page<T> {

    private final List<T> content;
    private final int pageNumber;
    private final int pageSize;
    private final long totalCount;

    public Page(final List<T> content, final int pageNumber, final int pageSize, final long totalCount) {
        this.content = content;
        this.pageNumber = pageNumber;
        this.pageSize = pageSize;
        this.totalCount = totalCount;
    }

    public List<T> getContent()  { return content == null ? Collections.emptyList() : Collections.unmodifiableList(content); }
    public int getPageNumber()   { return pageNumber; }
    public int getPageSize()     { return pageSize; }
    public long getTotalCount()  { return totalCount; }

    public int getTotalPages()       { return totalCount == 0 ? 1 : (int) Math.ceil((double) totalCount / pageSize); }
    public boolean hasPreviousPage() { return pageNumber > 1; }
    public boolean hasNextPage()     { return pageNumber < getTotalPages(); }
}
