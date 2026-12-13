package com.dframework.core.icon;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class DIconsTest {

    /**
     * Every icon id the demos, plugins, toasts, dialogs and App Manager ask for,
     * by where it's used. If one is renamed or missing, this fails.
     */
    private static final Map<String, List<String>> MAPPED = Map.of(
            "Swing demo Outlook bar", List.of("controls", "fields", "toasts", "table", "notes", "log-call",
                    "open-call", "my-calls", "time-sheet", "users", "settings", "backup", "about"),
            "JavaFX demo Outlook bar", List.of("fields", "table"),
            "plugins", List.of("app-manager", "dns-dig", "git-browser", "time-in-java", "d-server",
                    "port-watch", "certificate-inspector"),
            "menus and breadcrumbs", List.of("command-palette", "exit", "dframework"),
            "toasts and dialogs", List.of("info", "success", "warning", "error", "help"),
            "App Manager", List.of("refresh", "exit", "run", "stop", "ai-explanation", "services"),
            "D Server", List.of("run", "stop", "folder", "open", "copy", "logs", "ai-explanation"));

    @AfterEach
    void backToTheDefault() {
        DIcons.setIconSet(IconSet.JEWELS);
    }

    @Test
    void everyMappedIdLoadsInEverySetThatHasIt() throws IOException {
        for (Map.Entry<String, List<String>> place : MAPPED.entrySet()) {
            for (String id : place.getValue()) {
                for (boolean dark : new boolean[] {false, true}) {
                    assertThat(DIcons.spectrum(id, 16, dark)).as(place.getKey() + ": flat " + id).isPresent();
                }
                if (DIcons.jewelIds().contains(id)) {
                    assertPng(DIcons.jewel(id, 48).orElseThrow(), 48);
                }
            }
        }
    }

    @Test
    void everyBundledIconIsThereAtEverySizeAndTheRightSize() throws IOException {
        for (String id : DIcons.jewelIds()) {
            for (int size : DIcons.JEWEL_SIZES) {
                assertPng(DIcons.jewel(id, size).orElseThrow(() -> new AssertionError("jewel " + id)), size);
            }
        }
        for (String id : DIcons.spectrumIds()) {
            for (int size : DIcons.SPECTRUM_SIZES) {
                for (boolean dark : new boolean[] {false, true}) {
                    assertPng(DIcons.spectrum(id, size, dark)
                            .orElseThrow(() -> new AssertionError("flat " + id)), size);
                }
            }
        }
        assertThat(DIcons.jewelIds()).hasSize(34);
        assertThat(DIcons.spectrumIds()).hasSize(93);
    }

    @Test
    void theIdsAreExactlyThoseInErinsManifests() throws IOException {
        assertThat(DIcons.jewelIds()).isEqualTo(manifestIds("jewels"));
        assertThat(DIcons.spectrumIds()).isEqualTo(manifestIds("spectrum"));
    }

    @Test
    void everyIconComesInAllFourColoursAtEverySize() throws IOException {
        for (IconColour colour : IconColour.values()) {
            if (colour == IconColour.DEFAULT) {
                continue;
            }
            String file = "-" + colour.name().toLowerCase(Locale.ROOT) + ".png";
            for (String id : DIcons.jewelIds()) {
                for (int size : DIcons.JEWEL_SIZES) {
                    URL url = DIcons.jewel(id, size, colour).orElseThrow();
                    assertThat(url.getPath()).endsWith("/jewels/" + size + "/" + id + file);
                    assertPng(url, size);
                }
            }
            for (String id : DIcons.spectrumIds()) {
                for (int size : DIcons.SPECTRUM_SIZES) {
                    for (boolean dark : new boolean[] {false, true}) {
                        URL url = DIcons.spectrum(id, size, dark, colour).orElseThrow();
                        assertThat(url.getPath())
                                .endsWith("/" + (dark ? "dark" : "light") + "/" + size + "/" + id + file);
                        assertPng(url, size);
                    }
                }
            }
        }
    }

    @Test
    void noColourMeansTheHomeColour() {
        assertThat(DIcons.jewel("dns-dig", 48).orElseThrow().getPath()).endsWith("/48/dns-dig.png");
        assertThat(DIcons.jewel("dns-dig", 48, IconColour.DEFAULT)).isEqualTo(DIcons.jewel("dns-dig", 48));
        assertThat(DIcons.spectrum("error", 16, true, IconColour.DEFAULT)).isEqualTo(DIcons.spectrum("error", 16, true));
    }

    @Test
    void aMissingColourFallsBackToTheHomeColour() {
        // No real icon lacks a colour, so test resources add one that has only its home colour.
        assertThat(DIcons.jewel("test-home-only", 48, IconColour.RUBY).orElseThrow().getPath())
                .endsWith("/48/test-home-only.png");
        assertThat(DIcons.jewel("no-such-icon", 48, IconColour.RUBY)).isEmpty();
    }

    @Test
    void eachSetPassesTheColourOn() {
        IconColour ruby = IconColour.RUBY;
        assertThat(DIcons.large(IconSet.JEWELS, "dns-dig", 48, false, ruby)).isEqualTo(DIcons.jewel("dns-dig", 48, ruby));
        assertThat(DIcons.large(IconSet.JEWELS, "network", 48, true, ruby)).as("no jewel: the flat icon")
                .isEqualTo(DIcons.spectrum("network", 48, true, ruby));
        assertThat(DIcons.large(IconSet.SPECTRUM, "dns-dig", 32, true, ruby))
                .isEqualTo(DIcons.spectrum("dns-dig", 32, true, ruby));
        assertThat(DIcons.large(IconSet.CLASSIC, "dns-dig", 48, false, ruby)).isEmpty();
        assertThat(DIcons.small(IconSet.JEWELS, "save", 16, false, ruby))
                .isEqualTo(DIcons.spectrum("save", 16, false, ruby));
        assertThat(DIcons.small(IconSet.CLASSIC, "save", 16, false, ruby)).isEmpty();
    }

    @Test
    void lightAndDarkAreDifferentPictures() {
        assertThat(DIcons.spectrum("save", 16, false)).isNotEqualTo(DIcons.spectrum("save", 16, true));
    }

    @Test
    void sizesInBetweenTakeTheNextOneUp() {
        assertThat(DIcons.fit(DIcons.SPECTRUM_SIZES, 20)).isEqualTo(24);
        assertThat(DIcons.fit(DIcons.SPECTRUM_SIZES, 16)).isEqualTo(16);
        assertThat(DIcons.fit(DIcons.SPECTRUM_SIZES, 128)).isEqualTo(64);   // the largest there is
        assertThat(DIcons.fit(DIcons.JEWEL_SIZES, 32)).isEqualTo(48);
        assertThat(DIcons.jewel("dns-dig", 100).orElseThrow().getPath()).endsWith("/128/dns-dig.png");
    }

    @Test
    void unknownIdsAreEmpty() {
        assertThat(DIcons.jewel("no-such-icon", 48)).isEmpty();
        assertThat(DIcons.spectrum("save", 16, false)).isPresent();
        assertThat(DIcons.jewel("save", 48)).isEmpty();   // a flat icon, not a jewel
    }

    @Test
    void eachSetChoosesItsPictures() {
        assertThat(DIcons.large(IconSet.JEWELS, "dns-dig", 48, false)).isEqualTo(DIcons.jewel("dns-dig", 48));
        assertThat(DIcons.large(IconSet.SPECTRUM, "dns-dig", 32, true)).isEqualTo(DIcons.spectrum("dns-dig", 32, true));
        assertThat(DIcons.large(IconSet.CLASSIC, "dns-dig", 48, false)).isEmpty();
        assertThat(DIcons.large(IconSet.JEWELS, "network", 48, true)).as("no jewel: the flat icon")
                .isEqualTo(DIcons.spectrum("network", 48, true));
        assertThat(DIcons.small(IconSet.JEWELS, "save", 16, false)).isEqualTo(DIcons.spectrum("save", 16, false));
        assertThat(DIcons.small(IconSet.CLASSIC, "save", 16, false)).isEmpty();
        assertThat(DIcons.barIconSize(IconSet.JEWELS)).isEqualTo(48);
        assertThat(DIcons.barIconSize(IconSet.SPECTRUM)).isEqualTo(32);
        assertThat(DIcons.barIconSize(IconSet.CLASSIC)).isEqualTo(32);
    }

    @Test
    void listenersHearChangesOnly() {
        List<IconSet> heard = new ArrayList<>();
        Consumer<IconSet> listener = heard::add;
        DIcons.addIconSetListener(listener);
        try {
            DIcons.setIconSet(IconSet.JEWELS);   // already the set: no news
            DIcons.setIconSet(IconSet.CLASSIC);
            DIcons.setIconSet(IconSet.SPECTRUM);
        } finally {
            DIcons.removeIconSetListener(listener);
        }
        DIcons.setIconSet(IconSet.JEWELS);
        assertThat(heard).containsExactly(IconSet.CLASSIC, IconSet.SPECTRUM);
        assertThat(IconSet.JEWELS.displayName()).isEqualTo("Spectrum Jewels");
    }

    /** The ids in a pack's manifest.json, which is simple enough to read without a JSON parser. */
    private static Set<String> manifestIds(String pack) throws IOException {
        try (InputStream in = DIcons.class.getResourceAsStream("/com/dframework/core/icons/" + pack + "/manifest.json")) {
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"").matcher(json).results()
                    .map(match -> match.group(1)).collect(Collectors.toSet());
        }
    }

    private static void assertPng(URL url, int size) throws IOException {
        BufferedImage image = ImageIO.read(url);
        assertThat(image).as(url.toString()).isNotNull();
        assertThat(image.getWidth()).as(url.toString()).isEqualTo(size);
        assertThat(image.getHeight()).as(url.toString()).isEqualTo(size);
        assertThat(image.getColorModel().hasAlpha()).as(url + " is transparent").isTrue();
    }
}
