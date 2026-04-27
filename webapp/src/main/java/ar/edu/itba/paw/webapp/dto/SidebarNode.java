package ar.edu.itba.paw.webapp.dto;

import java.util.Collections;
import java.util.List;

/**
 * Recursive node for the rent dashboard sidebar.
 * - Leaf  → no children, slug = filter slug, checked = whether the user selected it.
 * - Group → has children; checked = all children checked; indeterminate = some but not all.
 */
public class SidebarNode {
    private final String id;
    private final String labelCode;
    private final long count;
    private final boolean checked;
    private final boolean indeterminate;
    private final boolean expanded;
    private final List<SidebarNode> children;
    /** Comma-separated list of leaf slugs covered by this node, used by the JS toggle handler. */
    private final String coveredLeaves;

    public SidebarNode(final String id, final String labelCode, final long count,
                       final boolean checked, final boolean indeterminate,
                       final boolean expanded, final List<SidebarNode> children,
                       final String coveredLeaves) {
        this.id = id;
        this.labelCode = labelCode;
        this.count = count;
        this.checked = checked;
        this.indeterminate = indeterminate;
        this.expanded = expanded;
        this.children = children == null ? Collections.emptyList() : children;
        this.coveredLeaves = coveredLeaves;
    }

    public String getId() { return id; }
    public String getLabelCode() { return labelCode; }
    public long getCount() { return count; }
    public boolean isChecked() { return checked; }
    public boolean isIndeterminate() { return indeterminate; }
    public boolean isExpanded() { return expanded; }
    public List<SidebarNode> getChildren() { return children; }
    public String getCoveredLeaves() { return coveredLeaves; }
    public boolean isLeaf() { return children.isEmpty(); }
}
