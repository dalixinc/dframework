package com.dframework.dvisualiser.swing;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.audit.AuditLog;
import com.dframework.dvisualiser.Curve;
import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.dvisualiser.Help;
import com.dframework.dvisualiser.Palette;
import com.dframework.dvisualiser.Range;
import com.dframework.dvisualiser.Sheet;
import com.dframework.dvisualiser.SheetDesk;
import com.dframework.dvisualiser.Waves;
import com.dframework.kb.swing.HelpWindow;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.nav.DOutlookBar;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;
import com.dframework.swing.theme.DTheme;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;
import javax.swing.JMenu;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DVisualiser's Swing screen, used as a person would, with no window. */
class EquationsViewTest {

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/dvisualiser-swing-" + UUID.randomUUID());
    private final DPluginHost host = new DPluginHost(AuditLog.inMemory(), settings);

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        settings.removeNode();
    }

    private EquationsView view() {
        DPluginPane pane = host.mount(new EquationsCartridge());
        pane.start();
        assertThat(pane.isFailed()).isFalse();
        return (EquationsView) pane.getView().orElseThrow();
    }

    @Test
    void theCartridgeIsInstalledAndKunststoffIsOnTheThemeMenu() {
        assertThat(DPluginHost.discover()).extracting(p -> p.id()).contains(DVisualiserInfo.EQUATIONS_ID, DVisualiserInfo.FOURIER_ID);
        assertThat(DTheme.available()).contains(DTheme.KUNSTSTOFF);
    }

    @Test
    void equationsAreAddedChangedHiddenAndRemoved() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            EquationsView view = view();
            assertThat(view.graph.curves()).extracting(Curve::text).containsExactly("y = x^2");
            view.add.doClick();
            view.rows.get(1).text.setText("y = 2x +");
            assertThat(view.rows.get(1).problem.isVisible()).isTrue();
            assertThat(view.graph.curves()).hasSize(1);
            view.rows.get(1).text.setText("y = 2x + 1");
            assertThat(view.rows.get(1).problem.isVisible()).isFalse();
            assertThat(view.graph.curves()).extracting(Curve::text).containsExactly("y = x^2", "y = 2x + 1");
            view.rows.get(0).show.doClick();
            assertThat(view.graph.curves()).extracting(Curve::text).containsExactly("y = 2x + 1");
            view.rows.get(1).remove.doClick();
            assertThat(view.rows).hasSize(1);
            assertThat(view.graph.curves()).isEmpty();
        });
    }

    @Test
    void eachLetterHasABoxThatChangesTheGraph() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            EquationsView view = view();
            assertThat(view.letters).isEmpty();
            view.rows.get(0).text.setText("y = c");
            view.letters.get("c").value.setText("7");
            assertThat(view.graph.curves().get(0).pieces().get(0).ys()[0]).isEqualTo(7);
            view.rows.get(0).text.setText("y = bx + c");
            assertThat(view.letters).containsOnlyKeys("b", "c");
            assertThat(view.letters.get("c").value.getText()).as("keeps its value").isEqualTo("7");
            view.letters.get("c").value.setText("seven");
            assertThat(view.letters.get("c").problem.isVisible()).isTrue();
            view.rows.get(0).text.setText("y = x");
            assertThat(view.letters).isEmpty();
        });
    }

    @Test
    void theRangesCanBeTypedOrLeftToBeChosen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            EquationsView view = view();
            Range chosen = view.graph.y();
            EquationsView.box(view.x.from).setText("0");
            assertThat(view.x.problem.isVisible()).isTrue();
            EquationsView.box(view.x.to).setText("pi");
            assertThat(view.x.problem.isVisible()).isFalse();
            assertThat(view.graph.x()).isEqualTo(new Range(0, Math.PI));
            EquationsView.box(view.y.from).setText("3");
            EquationsView.box(view.y.to).setText("2");
            assertThat(view.y.problem.getText()).contains("less than");
            EquationsView.box(view.y.to).setText("5");
            assertThat(view.y.problem.isVisible()).isFalse();
            assertThat(view.graph.y()).isEqualTo(new Range(3, 5));
            for (var end : List.of(view.x.from, view.x.to, view.y.from, view.y.to)) {
                EquationsView.box(end).setText("");
            }
            assertThat(view.graph.x()).isEqualTo(new Range(-10, 10));
            assertThat(view.graph.y()).isEqualTo(chosen);
        });
    }

    @Test
    void theArrowsMoveTheEndsAndDrawTheGraphAgain() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            EquationsView view = view();
            view.x.to.setValue(view.x.to.getNextValue());
            assertThat(view.graph.x()).isEqualTo(new Range(-10, 11));
            view.x.to.setValue(view.x.to.getNextValue());
            view.x.from.setValue(view.x.from.getPreviousValue());
            assertThat(view.graph.x()).isEqualTo(new Range(-12, 12));
            assertThat(EquationsView.box(view.x.from).getText()).isEqualTo("-12");
            EquationsView.box(view.x.to).setText("");
            view.x.to.setValue(view.x.to.getNextValue());
            assertThat(EquationsView.box(view.x.to).getText()).as("empty again, then from the graph's").isEqualTo("11");
            view.y.to.setValue(view.y.to.getPreviousValue());
            assertThat(view.graph.y().to()).as("down to a round number").isEqualTo(150);
            assertThat(view.y.problem.isVisible()).isFalse();
        });
    }

    /** Whether a pixel is the first curve's colour, or nearly: the edges of a line are blended with what's behind it. */
    private static boolean isCurve(int rgb) {
        int curve = Palette.rgb(0, false);
        return Math.abs((rgb >> 16 & 0xFF) - (curve >> 16 & 0xFF)) < 40 && Math.abs((rgb >> 8 & 0xFF) - (curve >> 8 & 0xFF)) < 40
                && Math.abs((rgb & 0xFF) - (curve & 0xFF)) < 40;
    }

    @Test
    void theCurveIsOnTheScreenInItsColour() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            EquationsView view = view();
            view.setSize(800, 500);
            layOut(view);
            BufferedImage image = new BufferedImage(800, 500, BufferedImage.TYPE_INT_RGB);
            view.paint(image.getGraphics());
            int found = 0;
            for (int x = 320; x < 800; x++) {
                for (int y = 60; y < 500; y++) {
                    if (isCurve(image.getRGB(x, y))) {
                        found++;
                    }
                }
            }
            assertThat(found).isGreaterThan(200);
        });
    }

    private static void layOut(Component part) {
        part.doLayout();
        if (part instanceof Container container) {
            for (Component child : container.getComponents()) {
                layOut(child);
            }
        }
    }

    @Test
    void sineWavesAreAddedTowardsAShape() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            FourierView waves = new FourierView(new Waves());
            assertThat(waves.graph.curves()).hasSize(5);
            waves.slider.setValue(7);
            assertThat(waves.count.getValue()).isEqualTo(7);
            assertThat(waves.graph.curves().getLast().text()).isEqualTo("Sum of 7 sine waves");
            waves.count.setValue(4);
            assertThat(waves.slider.getValue()).isEqualTo(4);
            waves.each.doClick();
            waves.target.doClick();
            assertThat(waves.graph.curves()).hasSize(1);
            waves.shape.setSelectedItem(Waves.Shape.SAWTOOTH);
            assertThat(waves.formula.getText()).startsWith("y = 2/\u03c0 (sin x \u2212 sin 2x / 2");
            assertThat(waves.note.getText()).contains("Every sine wave");
        });
    }

    @Test
    void playAddsThemOneAtATimeAndStops() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            FourierView waves = new FourierView(new Waves());
            waves.slider.setValue(Waves.MOST);
            waves.play.doClick();
            assertThat(waves.play.getText()).isEqualTo("Stop");
            assertThat(waves.count.getValue()).as("from the first again").isEqualTo(1);
            waves.play.doClick();
            assertThat(waves.play.getText()).isEqualTo("Play");
            assertThat(waves.timer.isRunning()).isFalse();
        });
    }

    @Test
    void aboutSaysWhoBuiltIt() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertThat(Branding.about().getComponents())
                .filteredOn(JTextArea.class::isInstance).singleElement()
                .satisfies(text -> assertThat(((JTextArea) text).getText()).contains("Built by Image 7 Synthetics")));
    }

    /** A person who always chooses this file. */
    private record Answers(Path file) implements SheetDesk.Asks {
        @Override
        public Path open() {
            return file;
        }

        @Override
        public Path saveAs(String name, Path from) {
            return file;
        }

        @Override
        public SheetDesk.Unsaved unsaved(String name) {
            return SheetDesk.Unsaved.DISCARD;
        }

        @Override
        public void problem(String title, String why) {
            throw new AssertionError(title + ": " + why);
        }
    }

    @Test
    void savedEquationsOpenAsTheyWere(@TempDir Path folder) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Sheet sheet = new Sheet();
            sheet.add("y = m*x");
            EquationsView view = new EquationsView(new SheetDesk(sheet, new Answers(folder.resolve("mine.dvis"))));
            String[] title = {""};
            view.onTitle(now -> title[0] = now);
            view.letters.get("m").value.setText("3");
            view.rows.get(0).show.doClick();
            EquationsView.box(view.x.from).setText("0");
            EquationsView.box(view.x.to).setText("4");
            assertThat(title[0]).isEqualTo("Untitled, not saved - DVisualiser");
            view.save();
            assertThat(title[0]).isEqualTo("mine.dvis - DVisualiser");
            view.startNew();
            assertThat(view.rows).singleElement().satisfies(row -> assertThat(row.text.getText()).isEmpty());
            assertThat(view.letters).isEmpty();
            assertThat(EquationsView.box(view.x.from).getText()).isEmpty();
            view.open();
            assertThat(view.rows.get(0).text.getText()).isEqualTo("y = m*x");
            assertThat(view.rows.get(0).show.isSelected()).isFalse();
            assertThat(view.letters.get("m").value.getText()).isEqualTo("3");
            assertThat(view.graph.x()).isEqualTo(new Range(0, 4));
            assertThat(title[0]).isEqualTo("mine.dvis - DVisualiser");
            view.rows.get(0).show.doClick();
            assertThat(view.graph.curves().get(0).pieces().get(0).ys()[0]).isZero();
        });
    }

    @Test
    void theFileMenuIsForTheEquations() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                DApplet applet = new DApplet(DVisualiserInfo.deck(null), DPluginHost::discover, AuditLog.inMemory(), settings);
                DVisualiserApp.fillFileMenu(applet);
                applet.host().getPanes().forEach(DPluginPane::start);
                applet.bar().setSelectedItem(applet.bar().getGroups().get(0).getItems().get(1));
                JMenu file = applet.frame().getJMenuBar().getMenu(0);
                assertThat(List.of(file.getItem(0).getText(), file.getItem(1).getText(), file.getItem(2).getText(),
                        file.getItem(3).getText())).containsExactly("New", "Open...", "Save", "Save As...");
                file.getItem(0).doClick(0);
                assertThat(applet.bar().getSelectedItem().orElseThrow().getText()).isEqualTo(DVisualiserInfo.EQUATIONS_NAME);
                assertThat(applet.goTo(EquationsView.class).orElseThrow().rows.get(0).text.getText()).isEmpty();
                applet.dispose();
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
    }

    @Test
    void theHelpIsOnTheMenuAndTheBarAndTheScreenStays() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                DApplet applet = new DApplet(DVisualiserInfo.deck(null), DPluginHost::discover, AuditLog.inMemory(), settings);
                DVisualiserApp.fillFileMenu(applet);
                DVisualiserApp.fillAdmin(applet, DVisualiserApp.export(DVisualiserInfo.deck(null)));
                assertThat(java.util.Arrays.stream(applet.frame().getJMenuBar().getMenu(0).getMenuComponents())
                        .filter(javax.swing.JMenuItem.class::isInstance).map(item -> ((javax.swing.JMenuItem) item).getText()))
                        .contains("Export DVisualiser…");
                JMenu menu = applet.frame().getJMenuBar().getMenu(applet.frame().getJMenuBar().getMenuCount() - 1);
                assertThat(List.of(menu.getItem(0).getText(), menu.getItem(1).getText())).containsExactly("DVisualiser Help", "About DVisualiser");
                assertThat(menu.getItem(0).getAccelerator()).isEqualTo(KeyStroke.getKeyStroke("F1"));
                assertThat(applet.bar().getGroups()).extracting(DOutlookBar.Group::getTitle).containsExactly("DVisualiser", "Admin");
                List<DOutlookBar.Item> admin = applet.bar().getGroups().get(1).getItems();
                assertThat(admin).extracting(DOutlookBar.Item::getText).containsExactly("DVisualiser Help", "Export DVisualiser", "About DVisualiser");
                assertThat(admin).allSatisfy(item -> assertThat(item.getIcon()).isNotNull());
                DOutlookBar.Item before = applet.bar().getSelectedItem().orElseThrow();
                HelpWindow help = HelpWindow.of(applet.frame(), Help.DECK);
                help.setFocusableWindowState(false);   // other modules' tests, at the same time, may need the keyboard
                applet.bar().setSelectedItem(admin.get(0));
                assertThat(help.isVisible()).isTrue();
                assertThat(help.getModalityType()).isEqualTo(java.awt.Dialog.ModalityType.MODELESS);
                assertThat(applet.bar().getSelectedItem()).contains(before);
                applet.frame().dispose();
                applet.dispose();
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
    }
}
