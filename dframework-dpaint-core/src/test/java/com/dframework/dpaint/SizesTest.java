package com.dframework.dpaint;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The size being typed, the zoom, and the App Deck. */
class SizesTest {

    @Test
    void aNewSizeKeepsTheProportionsOrNot() {
        NewSize size = new NewSize(800, 600);
        size.setWidth(400);
        assertThat(size.pixelsHigh()).isEqualTo(300);
        size.setHeight(1200);
        assertThat(size.pixelsWide()).isEqualTo(1600);
        size.setKept(false);
        size.setWidth(10);
        assertThat(size.pixelsHigh()).isEqualTo(1200);
        size.setKept(true);
        assertThat(size.height()).isEqualTo(8);
    }

    @Test
    void aNewSizeCanBeAPercentage() {
        NewSize size = new NewSize(801, 601);
        size.setPercent(true);
        assertThat(size.width()).isEqualTo(100);
        size.setWidth(50);
        assertThat(size.height()).isEqualTo(50);
        assertThat(size.pixelsWide()).isEqualTo(401);
        size.setPercent(false);
        assertThat(size.width()).isEqualTo(401);
        size.setWidth(0);
        assertThat(size.pixelsWide()).as("which can't be done, and is said").isZero();
        NewSize thin = new NewSize(1000, 2);
        thin.setWidth(10);
        assertThat(thin.pixelsHigh()).isEqualTo(1);
    }

    @Test
    void zoomGoesInStepsAndFits() {
        assertThat(Zoom.in(100)).isEqualTo(150);
        assertThat(Zoom.in(110)).isEqualTo(150);
        assertThat(Zoom.out(110)).isEqualTo(100);
        assertThat(Zoom.in(3200)).isEqualTo(3200);
        assertThat(Zoom.out(3)).isEqualTo(5);
        assertThat(Zoom.fit(4000, 3000, 800, 800)).isEqualTo(20);
        assertThat(Zoom.fit(40, 30, 800, 800)).isEqualTo(100);
    }

    @Test
    void theAppDeckHasThePaintCartridge() throws Exception {
        assertThat(DPaintInfo.deck(null).items()).extracting(item -> item.plugin()).containsExactly(DPaintInfo.PAINT_ID);
        assertThat(DPaintInfo.about()).contains("Built by Image 7 Synthetics");
        assertThat(DPaintInfo.class.getResource(DPaintInfo.LOGO)).isNotNull();
        assertThat(Colours.ALL).hasSize(4 * Colours.ROW).doesNotHaveDuplicates();
        assertThat(Colours.hex(0xC62828)).isEqualTo("#C62828");
    }
}
