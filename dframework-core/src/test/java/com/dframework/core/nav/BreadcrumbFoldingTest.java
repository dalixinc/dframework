package com.dframework.core.nav;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BreadcrumbFoldingTest {

    // Home › Reports › Customers › Acme Ltd › Call #1042, with 10-pixel separators and a 12-pixel "…"
    private static final double[] WIDTHS = {40, 60, 80, 70, 90};

    @Test
    void measuresSeparatorsBetweenCrumbsAndTheEllipsisWhenFolded() {
        assertThat(BreadcrumbFolding.width(WIDTHS, 10, 12, 0)).isEqualTo(340 + 4 * 10);
        // Reports and Customers folded: Home › … › Acme Ltd › Call #1042
        assertThat(BreadcrumbFolding.width(WIDTHS, 10, 12, 2)).isEqualTo(40 + 70 + 90 + 2 * 10 + 12 + 10);
    }

    @Test
    void foldsFromTheSecondCrumbUntilTheRestFits() {
        assertThat(BreadcrumbFolding.hiddenCount(WIDTHS, 10, 12, 1000)).isZero();
        assertThat(BreadcrumbFolding.hiddenCount(WIDTHS, 10, 12, 380)).isZero();
        assertThat(BreadcrumbFolding.hiddenCount(WIDTHS, 10, 12, 379)).isEqualTo(1);
        assertThat(BreadcrumbFolding.hiddenCount(WIDTHS, 10, 12, 252)).isEqualTo(2);
    }

    @Test
    void alwaysKeepsTheFirstAndLast() {
        assertThat(BreadcrumbFolding.hiddenCount(WIDTHS, 10, 12, 10)).isEqualTo(3);
        assertThat(BreadcrumbFolding.hiddenCount(new double[] {40, 90}, 10, 12, 10)).isZero();
        assertThat(BreadcrumbFolding.hiddenCount(new double[0], 10, 12, 0)).isZero();
    }
}
