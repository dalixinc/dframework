package com.dframework.fx;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import javafx.scene.image.Image;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;

/** Mirrors {@code SwingIconsTest}: the two toolkits must choose the same pictures. */
class FxIconsTest {

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    @BeforeEach
    void startLight() throws Exception {
        onFx(() -> FxThemeManager.apply(FxTheme.PRIMER_LIGHT));   // the theme is shared by every test: set it
    }

    @AfterEach
    void backToTheDefault() throws Exception {
        onFx(() -> DIcons.setIconSet(IconSet.JEWELS));
    }

    @Test
    void everyColourIsADifferentPicture() throws Exception {
        onFx(() -> {
            for (String id : new String[] {"port-watch", "dns-dig"}) {
                long jewels = Arrays.stream(IconColour.values()).skip(1)
                        .map(c -> pixels(FxIcons.jewel(id, 48, c).orElseThrow())).distinct().count();
                long flats = Arrays.stream(IconColour.values()).skip(1)
                        .map(c -> pixels(FxIcons.spectrum(id, 16, c).orElseThrow())).distinct().count();

                assertThat(jewels).as("jewel " + id).isEqualTo(4);
                assertThat(flats).as("flat " + id).isEqualTo(4);
            }
        });
    }

    @Test
    void colourAndThemeAreIndependent() throws Exception {
        onFx(() -> {
            Image lightRuby = FxIcons.small("save", 16, IconColour.RUBY).orElseThrow();
            Image lightCyan = FxIcons.small("save", 16, IconColour.CYAN).orElseThrow();
            FxThemeManager.apply(FxTheme.PRIMER_DARK);
            Image darkRuby = FxIcons.small("save", 16, IconColour.RUBY).orElseThrow();
            FxThemeManager.apply(FxTheme.PRIMER_LIGHT);

            assertThat(pixels(darkRuby)).isNotEqualTo(pixels(lightRuby));
            assertThat(pixels(lightCyan)).isNotEqualTo(pixels(lightRuby));
            assertThat(FxIcons.small("save", 16, IconColour.RUBY)).as("cached").containsSame(lightRuby);
        });
    }

    @Test
    void askingForNoColourIsTheDefault() throws Exception {
        onFx(() -> {
            assertThat(FxIcons.jewel("dns-dig", 48)).isEqualTo(FxIcons.jewel("dns-dig", 48, IconColour.DEFAULT));
            assertThat(FxIcons.spectrum("error", 16)).isEqualTo(FxIcons.spectrum("error", 16, IconColour.DEFAULT));
        });
    }

    @Test
    void largeUsesTheFlatIconWhenThereIsNoJewel() throws Exception {
        onFx(() -> {
            assertThat(FxIcons.jewel("network", 48)).isEmpty();
            assertThat(FxIcons.large("network", 48)).isPresent().isEqualTo(FxIcons.spectrum("network", 48));
        });
    }

    @Test
    void classicHasNoColouredIconsEither() throws Exception {
        onFx(() -> {
            DIcons.setIconSet(IconSet.CLASSIC);

            assertThat(FxIcons.large("dns-dig", 48, IconColour.RUBY)).isEmpty();
            assertThat(FxIcons.small("save", 16, IconColour.RUBY)).isEmpty();
        });
    }

    /** The picture as text, so two can be compared. */
    private static String pixels(Image image) {
        StringBuilder out = new StringBuilder();
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                out.append(Integer.toHexString(image.getPixelReader().getArgb(x, y))).append(' ');
            }
        }
        return out.toString();
    }
}
