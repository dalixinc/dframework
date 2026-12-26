package com.dframework.tracker.fx;

import com.dframework.tracker.TrackerInfo;
import com.dframework.tracker.report.Reports;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.List;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperPrint;

/**
 * Shows a report as its pages, a page at a time, with buttons to print it and to save it as a web page. JasperReports
 * draws the pages; JavaFX only shows them.
 */
final class FxReportWindow {

    private final JasperPrint print;
    private final List<byte[]> pages;
    private final ImageView page = new ImageView();
    private final Label where = new Label();
    private final Label said = new Label();
    private final Button previous = new Button("Previous page");
    private final Button next = new Button("Next page");
    private int at;

    private FxReportWindow(JasperPrint print) throws JRException {
        this.print = print;
        this.pages = Reports.pages(print, 1.1f);
    }

    static Stage show(Window owner, String title, JasperPrint print) throws JRException {
        return new FxReportWindow(print).open(owner, title);
    }

    private Stage open(Window owner, String title) {
        Stage stage = new Stage();
        stage.setTitle(title + " - " + TrackerInfo.NAME);
        if (owner != null) {
            stage.initOwner(owner);
        }
        Button printIt = new Button("Print\u2026");
        printIt.setOnAction(e -> {
            try {
                said.setText(Reports.print(print) ? "Sent to the printer." : "");
            } catch (JRException ex) {
                said.setText("Can't print: " + ex.getMessage());
            }
        });
        Button save = new Button("Save as web page\u2026");
        save.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Save " + title + " as a web page");
            chooser.setInitialFileName(title.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-") + ".html");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Web page", "*.html"));
            File file = chooser.showSaveDialog(stage);
            if (file != null) {
                try {
                    Reports.saveHtml(print, file.toPath());
                    said.setText("Saved " + file.getName() + ".");
                } catch (JRException ex) {
                    said.setText("Can't save it: " + ex.getMessage());
                }
            }
        });
        previous.setOnAction(e -> turn(-1));
        next.setOnAction(e -> turn(1));
        HBox bar = new HBox(6, previous, next, where, printIt, save, said);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(6, 8, 6, 8));
        page.setPreserveRatio(true);
        StackPane paper = new StackPane(page);
        paper.setPadding(new Insets(12));
        paper.setStyle("-fx-background-color: #8A8A8A;");
        ScrollPane scroll = new ScrollPane(paper);
        scroll.setFitToWidth(true);
        BorderPane root = new BorderPane(scroll);
        root.setTop(bar);
        turn(0);
        stage.setScene(new Scene(root, 960, 620));
        stage.show();
        return stage;
    }

    private void turn(int by) {
        at = Math.max(0, Math.min(pages.size() - 1, at + by));
        if (!pages.isEmpty()) {
            page.setImage(new Image(new ByteArrayInputStream(pages.get(at))));
        }
        where.setText("Page " + (pages.isEmpty() ? 0 : at + 1) + " of " + pages.size());
        previous.setDisable(at == 0);
        next.setDisable(at >= pages.size() - 1);
    }
}
