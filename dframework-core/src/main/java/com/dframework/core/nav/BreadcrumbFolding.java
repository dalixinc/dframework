package com.dframework.core.nav;

/**
 * How a breadcrumb bar folds a long path into "…", in Swing and JavaFX
 * alike: crumbs 1, 2, 3… are hidden in turn until the rest fits, and the
 * first and last crumbs always stay. A separator follows every crumb but
 * the last, and the "…" brings a separator of its own.
 */
public final class BreadcrumbFolding {

    private BreadcrumbFolding() {
    }

    /**
     * How many crumbs to hide, starting from the second.
     *
     * @param crumbWidths    each crumb's preferred width, first to last
     * @param separatorWidth the width of one separator
     * @param ellipsisWidth  the width of the "…" link
     * @param available      the room there is
     * @return 0 when everything fits; never more than {@code crumbWidths.length - 2}
     */
    public static int hiddenCount(double[] crumbWidths, double separatorWidth, double ellipsisWidth, double available) {
        int n = crumbWidths.length;
        int hide = 0;
        while (n > 2 && hide < n - 2 && width(crumbWidths, separatorWidth, ellipsisWidth, hide) > available) {
            hide++;
        }
        return hide;
    }

    /** The width of the path with crumbs {@code 1..hide} folded away. */
    public static double width(double[] crumbWidths, double separatorWidth, double ellipsisWidth, int hide) {
        int n = crumbWidths.length;
        double width = 0;
        for (int i = 0; i < n; i++) {
            if (i >= 1 && i <= hide) {
                continue;
            }
            width += crumbWidths[i];
            if (i < n - 1) {
                width += separatorWidth;
            }
        }
        if (hide > 0) {
            width += ellipsisWidth + separatorWidth;
        }
        return width;
    }
}
