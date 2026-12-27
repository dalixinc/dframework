package com.dframework.dscribbler.swing;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.swing.theme.DTheme;
import org.junit.jupiter.api.Test;

/** The Theme menu lists the themes that are available, and Kunststoff is only if its jar comes along. */
class ThemesTest {

    @Test
    void kunststoffIsOnTheThemeMenu() {
        assertThat(DTheme.available()).contains(DTheme.FLAT_LIGHT, DTheme.KUNSTSTOFF);
    }
}
