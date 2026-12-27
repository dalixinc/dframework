package com.dframework.demo;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.HierarchyEvent;
import java.io.IOException;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.dframework.serve.Browser;
import com.dframework.serve.WebLauncher;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.util.SwingIcons;
import com.dframework.swing.util.WrappedText;

/**
 * The Web group's screen: opens DFramework Web, the browser version, in the default browser. The work is in
 * {@link WebLauncher}; the JavaFX showcase's {@code WebPage} is the same screen.
 */
final class WebScreen extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient WebLauncher launcher;
    private final transient Supplier<WebLauncher.Found> finder;
    private transient WebLauncher.Found found;

    private final JLabel heading = new JLabel(WebLauncher.TITLE);
    final WrappedText status = new WrappedText("");
    final JButton open = new JButton("Open DFramework Web");
    final JButton stop = new JButton("Stop");
    final JButton copy = new JButton("Copy address");
    final JButton look = new JButton("Look again");

    WebScreen(WebLauncher launcher) {
        this(launcher, () -> WebLauncher.find(WebLauncher.usualStarts(DemoApp.class)));
    }

    /** @param finder where the built app is; tests give their own */
    WebScreen(WebLauncher launcher, Supplier<WebLauncher.Found> finder) {
        super(new BorderLayout());
        this.launcher = launcher;
        this.finder = finder;

        heading.setFont(heading.getFont().deriveFont(Font.BOLD, heading.getFont().getSize2D() * 1.3f));
        heading.setIconTextGap(10);
        SwingIcons.onChange(() -> heading.setIcon(SwingIcons.small("dframework", 32).orElse(null)));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        buttons.add(open);
        buttons.add(stop);
        buttons.add(copy);
        buttons.add(look);
        buttons.setAlignmentX(LEFT_ALIGNMENT);

        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        for (JComponent part : new JComponent[] {heading, new WrappedText(WebLauncher.INTRO), status}) {
            part.setAlignmentX(LEFT_ALIGNMENT);
            column.add(part);
            column.add(Box.createVerticalStrut(12));
        }
        column.add(buttons);
        add(column, BorderLayout.NORTH);

        open.addActionListener(e -> openInBrowser());
        stop.addActionListener(e -> {
            launcher.stop();
            refresh();
        });
        copy.addActionListener(e -> launcher.url().ifPresent(url -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(url), null);
            toast(DToast.Type.INFO, "Copied " + url);
        }));
        look.addActionListener(e -> lookAgain());
        lookAgain();
        // Look again each time the screen is shown, unless it's being served, so a build made or a change pulled
        // while the demo runs is noticed.
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()
                    && launcher.url().isEmpty()) {
                lookAgain();
            }
        });
    }

    /** Serves the app if it isn't being served, and asks the system to open it. */
    void openInBrowser() {
        if (!(found instanceof WebLauncher.Built built)) {
            return;
        }
        String url;
        try {
            url = launcher.start(built.dist());
        } catch (IOException e) {
            toast(DToast.Type.ERROR, "It couldn't be served: " + e.getMessage());
            return;
        }
        refresh();
        if (!Browser.open(url)) {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(url), null);
            toast(DToast.Type.INFO, "Couldn't open a browser here, so the address is on the clipboard: " + url);
        }
    }

    /** Looks for the built app again, after a build. */
    void lookAgain() {
        found = finder.get();
        refresh();
    }

    private void refresh() {
        boolean built = found instanceof WebLauncher.Built;
        // While it's served, an old build still says so: the served page is the old version.
        String outOfDate = found instanceof WebLauncher.Built b ? b.outOfDate().map(note -> " " + note).orElse("") : "";
        status.setText(launcher.url().map(url -> "Serving it at " + url + " (this computer only). Closing Master Studio "
                + "stops it." + outOfDate).orElse(found.status()));
        open.setEnabled(built);
        stop.setEnabled(launcher.url().isPresent());
        copy.setEnabled(launcher.url().isPresent());
        look.setVisible(!built);
        revalidate();
    }

    private void toast(DToast.Type type, String message) {
        if (isShowing()) {
            DToast.builder(this).type(type).message(message).show();
        }
    }
}
