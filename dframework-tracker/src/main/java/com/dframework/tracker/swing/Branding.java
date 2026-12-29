package com.dframework.tracker.swing;

import com.dframework.core.icon.DIcons;
import com.dframework.tracker.TrackerInfo;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JWindow;

/**
 * The Image 7 Synthetics logo, on Tracker Three's splash and in About Tracker Three, where Tracker Two had the
 * Independent Systems logo.
 */
public final class Branding {

    private static BufferedImage logo;

    private Branding() {
    }

    /** The logo, as it comes. */
    public static synchronized BufferedImage logo() {
        if (logo == null) {
            try (InputStream in = TrackerInfo.class.getResourceAsStream(TrackerInfo.LOGO)) {
                if (in == null) {
                    throw new IllegalStateException(TrackerInfo.LOGO + " is missing");
                }
                logo = ImageIO.read(in);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return logo;
    }

    /** The logo, this many pixels wide. */
    public static ImageIcon logo(int width) {
        BufferedImage image = logo();
        return new ImageIcon(image.getScaledInstance(width, image.getHeight() * width / image.getWidth(), Image.SCALE_SMOOTH));
    }

    /** Its icon, for its windows' corners and the taskbar. */
    static List<Image> icons() {
        return Stream.of(32, 64).flatMap(size -> DIcons.spectrum(TrackerInfo.ICON, size, false).stream())
                .map(url -> new ImageIcon(url).getImage()).toList();
    }

    /** The colour around the logo, so it sits on its own background. */
    public static Color paper() {
        return new Color(logo().getRGB(4, 4));
    }

    /** The splash, shown while the database opens. */
    public static JWindow splash() {
        JWindow window = new JWindow();
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(paper());
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0x2B2B48), 2),
                BorderFactory.createEmptyBorder(18, 26, 18, 26)));
        JLabel picture = new JLabel(logo(420));
        JLabel name = new JLabel(TrackerInfo.nameAndVersion());
        name.setFont(name.getFont().deriveFont(Font.BOLD, 20f));
        name.setForeground(new Color(0x1E1E3A));
        JLabel by = new JLabel("Built by " + TrackerInfo.BUILT_BY);
        by.setForeground(new Color(0x3A3A55));
        JLabel loading = new JLabel("Opening the database\u2026");
        loading.setName("loading");
        loading.setForeground(new Color(0x55556A));
        for (JComponent c : new JComponent[] {picture, name, by, loading}) {
            c.setAlignmentX(Component.CENTER_ALIGNMENT);
        }
        panel.add(picture);
        panel.add(Box.createVerticalStrut(10));
        panel.add(name);
        panel.add(Box.createVerticalStrut(4));
        panel.add(by);
        panel.add(Box.createVerticalStrut(12));
        panel.add(loading);
        window.setContentPane(panel);
        window.pack();
        window.setLocationRelativeTo(null);
        return window;
    }

    /** About Tracker Three: who built it, with the logo. */
    public static JComponent about() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        JLabel picture = new JLabel(logo(300));
        picture.setOpaque(true);
        picture.setBackground(paper());
        picture.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(picture, BorderLayout.NORTH);
        JTextArea text = new JTextArea(TrackerInfo.about());
        text.setName("about");
        text.setEditable(false);
        text.setOpaque(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setColumns(30);
        text.setPreferredSize(new Dimension(316, text.getPreferredSize().height + 24));
        panel.add(text, BorderLayout.CENTER);
        return panel;
    }

    public static void showAbout(Component owner) {
        JOptionPane.showMessageDialog(owner, about(), "About " + TrackerInfo.NAME, JOptionPane.PLAIN_MESSAGE);
    }
}
