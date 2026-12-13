package com.dframework.swing.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.util.Arrays;

import javax.swing.Icon;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;
import com.dframework.swing.theme.DTheme;
import com.dframework.swing.theme.ThemeManager;

/** Mirrors {@code FxIconsTest}: the two toolkits must choose the same pictures. */
class SwingIconsTest {

    private LookAndFeel original;

    @BeforeEach
    void startLight() {
        original = UIManager.getLookAndFeel();
        ThemeManager.apply(DTheme.FLAT_LIGHT);
    }

    @AfterEach
    void restore() throws Exception {
        DIcons.setIconSet(IconSet.JEWELS);
        UIManager.setLookAndFeel(original);
    }

    @Test
    void everyColourIsADifferentPicture() {
        for (String id : new String[] {"port-watch", "dns-dig"}) {
            long jewels = Arrays.stream(IconColour.values()).skip(1)
                    .map(c -> pixels(SwingIcons.jewel(id, 48, c).orElseThrow())).distinct().count();
            long flats = Arrays.stream(IconColour.values()).skip(1)
                    .map(c -> pixels(SwingIcons.spectrum(id, 16, c).orElseThrow())).distinct().count();

            assertThat(jewels).as("jewel " + id).isEqualTo(4);
            assertThat(flats).as("flat " + id).isEqualTo(4);
        }
    }

    @Test
    void colourAndThemeAreIndependent() {
        String lightRuby = pixels(SwingIcons.small("save", 16, IconColour.RUBY).orElseThrow());
        String lightCyan = pixels(SwingIcons.small("save", 16, IconColour.CYAN).orElseThrow());
        ThemeManager.apply(DTheme.FLAT_DARK);
        String darkRuby = pixels(SwingIcons.small("save", 16, IconColour.RUBY).orElseThrow());
        ThemeManager.apply(DTheme.FLAT_LIGHT);

        assertThat(darkRuby).isNotEqualTo(lightRuby);
        assertThat(lightCyan).isNotEqualTo(lightRuby);
        assertThat(pixels(SwingIcons.small("save", 16, IconColour.RUBY).orElseThrow())).isEqualTo(lightRuby);
    }

    @Test
    void askingForNoColourIsTheDefault() {
        assertThat(pixels(SwingIcons.jewel("dns-dig", 48).orElseThrow()))
                .isEqualTo(pixels(SwingIcons.jewel("dns-dig", 48, IconColour.DEFAULT).orElseThrow()));
        assertThat(pixels(SwingIcons.spectrum("error", 16).orElseThrow()))
                .isEqualTo(pixels(SwingIcons.spectrum("error", 16, IconColour.DEFAULT).orElseThrow()));
    }

    @Test
    void largeUsesTheFlatIconWhenThereIsNoJewel() {
        assertThat(SwingIcons.jewel("network", 48)).isEmpty();
        assertThat(pixels(SwingIcons.large("network", 48).orElseThrow()))
                .isEqualTo(pixels(SwingIcons.spectrum("network", 48).orElseThrow()));
    }

    @Test
    void classicHasNoColouredIconsEither() {
        DIcons.setIconSet(IconSet.CLASSIC);

        assertThat(SwingIcons.large("dns-dig", 48, IconColour.RUBY)).isEmpty();
        assertThat(SwingIcons.small("save", 16, IconColour.RUBY)).isEmpty();
    }

    /** What the icon draws, as text, so two can be compared. */
    private static String pixels(Icon icon) {
        int w = icon.getIconWidth();
        int h = icon.getIconHeight();
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        icon.paintIcon(null, image.getGraphics(), 0, 0);
        return Arrays.toString(image.getRGB(0, 0, w, h, null, 0, w));
    }
}
