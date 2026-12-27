package com.dframework.dvisualiser.swing;

import com.dframework.dvisualiser.DVisualiserInfo;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;

/** About DVisualiser, with the Image 7 Synthetics logo. */
final class Branding {

    private static final int WIDTH = 300;

    private Branding() {
    }

    private static BufferedImage logo() {
        try (InputStream in = DVisualiserInfo.class.getResourceAsStream(DVisualiserInfo.LOGO)) {
            if (in == null) {
                throw new IllegalStateException(DVisualiserInfo.LOGO + " is missing");
            }
            return ImageIO.read(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static JComponent about() {
        BufferedImage logo = logo();
        JLabel picture = new JLabel(new ImageIcon(logo.getScaledInstance(WIDTH,
                logo.getHeight() * WIDTH / logo.getWidth(), Image.SCALE_SMOOTH)));
        picture.setOpaque(true);
        picture.setBackground(new Color(logo.getRGB(4, 4)));   // the logo's own background
        picture.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        picture.getAccessibleContext().setAccessibleName(DVisualiserInfo.BUILT_BY);
        JTextArea text = new JTextArea(DVisualiserInfo.about());
        text.setName("about");
        text.setEditable(false);
        text.setOpaque(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setColumns(30);
        text.setPreferredSize(new Dimension(WIDTH + 16, text.getPreferredSize().height + 24));
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.add(picture, BorderLayout.NORTH);
        panel.add(text, BorderLayout.CENTER);
        return panel;
    }

    static void showAbout(Component owner) {
        JOptionPane.showMessageDialog(owner, about(), "About " + DVisualiserInfo.NAME, JOptionPane.PLAIN_MESSAGE);
    }
}
