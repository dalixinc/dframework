package com.dframework.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import javax.swing.Icon;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import com.dframework.core.icon.IconCatalogue;
import com.dframework.core.icon.IconCatalogue.Entry;
import com.dframework.core.icon.IconColour;

/** Mirrors the JavaFX showcase's {@code IconsPageTest}. */
class IconsScreenTest {

    private final List<String> copied = new ArrayList<>();

    @Test
    void showsEveryIconInEveryColourSizeAndTheme() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IconsScreen screen = new IconsScreen(copied::add);
            for (IconCatalogue pack : IconCatalogue.values()) {
                screen.pack.setSelectedItem(pack);
                assertThat(screen.icons.getModel().getSize()).isEqualTo(pack.entries().size());
                for (int size : pack.sizes()) {
                    screen.size.setSelectedItem(size);
                    for (IconColour colour : IconColour.values()) {
                        screen.colour.setSelectedItem(colour);
                        for (IconsScreen.Backdrop backdrop : IconsScreen.Backdrop.values()) {
                            screen.backdrop.setSelectedItem(backdrop);
                            Entry last = pack.entries().get(pack.entries().size() - 1);
                            Icon picture = screen.picture(last);
                            assertThat(picture).as(pack + " " + size + " " + colour + " " + backdrop).isNotNull();
                            assertThat(picture.getIconWidth()).isEqualTo(size);
                        }
                    }
                }
            }
        });
    }

    @Test
    void searchNarrowsTheListAndCounts() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IconsScreen screen = new IconsScreen(copied::add);
            assertThat(screen.count.getText()).isEqualTo("34 of 34");
            screen.search.setText("server");
            screen.pack.setSelectedItem(IconCatalogue.JEWELS);   // lists again, without waiting for the search delay

            assertThat(screen.count.getText()).isEqualTo("1 of 34");
            assertThat(screen.icons.getModel().getElementAt(0).id()).isEqualTo("d-server");
        });
    }

    @Test
    void enterCopiesTheSelectedId() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IconsScreen screen = new IconsScreen(copied::add);
            screen.icons.getActionMap().get("copy").actionPerformed(null);
            assertThat(copied).as("nothing selected").isEmpty();

            JFrame frame = new JFrame();   // the toast needs a window to appear in
            frame.add(screen);
            frame.setSize(800, 500);
            frame.setVisible(true);
            try {
                screen.icons.setSelectedIndex(0);
                screen.icons.getActionMap().get("copy").actionPerformed(null);
            } finally {
                frame.dispose();
            }
        });
        assertThat(copied).containsExactly("controls");
    }

    @Test
    void changingPackKeepsTheSizeIfItCan() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            IconsScreen screen = new IconsScreen(copied::add);
            screen.size.setSelectedItem(64);
            screen.pack.setSelectedItem(IconCatalogue.SPECTRUM);
            assertThat(screen.size.getSelectedItem()).isEqualTo(64);
            screen.size.setSelectedItem(16);
            screen.pack.setSelectedItem(IconCatalogue.JEWELS);
            assertThat(screen.size.getSelectedItem()).as("jewels have no 16").isEqualTo(48);
        });
    }
}
