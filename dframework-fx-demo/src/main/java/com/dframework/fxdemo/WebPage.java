package com.dframework.fxdemo;

import java.io.IOException;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.fx.FxIcons;
import com.dframework.fx.notify.DToast;
import com.dframework.serve.Browser;
import com.dframework.serve.WebLauncher;

/**
 * The Web group's page: opens DFramework Web, the browser version, in the default browser. The work is in
 * {@link WebLauncher}; the Swing demo's {@code WebScreen} is the same screen.
 */
final class WebPage extends VBox {

    private final WebLauncher launcher;
    private final Supplier<WebLauncher.Found> finder;
    private WebLauncher.Found found;

    private final Label heading = new Label(WebLauncher.TITLE);
    final Label status = wrapped("");
    final Button open = new Button("Open DFramework Web");
    final Button stop = new Button("Stop");
    final Button copy = new Button("Copy address");
    final Button look = new Button("Look again");

    WebPage(WebLauncher launcher) {
        this(launcher, () -> WebLauncher.find(WebLauncher.usualStarts(FxDemoApp.class)));
    }

    /** @param finder where the built app is; tests give their own */
    WebPage(WebLauncher launcher, Supplier<WebLauncher.Found> finder) {
        super(12);
        this.launcher = launcher;
        this.finder = finder;
        setPadding(new Insets(16, 18, 16, 18));

        heading.setStyle("-fx-font-weight: bold; -fx-font-size: 1.3em;");
        heading.setGraphicTextGap(10);
        FxIcons.onChange(() -> heading.setGraphic(FxIcons.view(FxIcons.small("dframework", 32), 32)));

        look.managedProperty().bind(look.visibleProperty());
        getChildren().addAll(heading, wrapped(WebLauncher.INTRO), status, new HBox(8, open, stop, copy, look));

        open.setOnAction(e -> openInBrowser());
        stop.setOnAction(e -> {
            launcher.stop();
            refresh();
        });
        copy.setOnAction(e -> launcher.url().ifPresent(url -> {
            copyToClipboard(url);
            toast(DToast::info, "Copied " + url);
        }));
        look.setOnAction(e -> lookAgain());
        lookAgain();
        // Look again each time the page is shown, unless it's being served, so a build made or a change pulled
        // while the demo runs is noticed.
        visibleProperty().addListener((o, was, now) -> {
            if (now && launcher.url().isEmpty()) {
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
            toast(DToast::error, "It couldn't be served: " + e.getMessage());
            return;
        }
        refresh();
        if (!Browser.open(url)) {
            copyToClipboard(url);
            toast(DToast::info, "Couldn't open a browser here, so the address is on the clipboard: " + url);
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
        open.setDisable(!built);
        stop.setDisable(launcher.url().isEmpty());
        copy.setDisable(launcher.url().isEmpty());
        look.setVisible(!built);
    }

    private static void copyToClipboard(String text) {
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
    }

    /** A toast, if this is in a showing window: it isn't while being tested. */
    private void toast(BiFunction<Node, String, DToast> kind, String message) {
        if (getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()) {
            kind.apply(this, message);
        }
    }

    private static Label wrapped(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }
}
