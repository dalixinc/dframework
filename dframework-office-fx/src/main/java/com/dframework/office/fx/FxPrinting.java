package com.dframework.office.fx;

import com.dframework.office.verba.PageLayout;
import com.dframework.office.verba.PageSetup;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.print.PageOrientation;
import javafx.print.Paper;
import javafx.print.Printer;
import javafx.print.PrinterJob;
import javafx.scene.Group;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.layout.GridPane;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;
import javafx.stage.Window;
import javafx.util.StringConverter;

/**
 * Prints a document. JavaFX's own print dialog belongs to java.awt, which has no screen here, and would print at once
 * without asking, so this one asks.
 */
final class FxPrinting {

    private FxPrinting() {
    }

    /** What to print, and where. The pages are numbered from 1. */
    record Choice(Printer printer, int from, int to, int copies) {
    }

    /** What a person chooses from. */
    static final class Form extends GridPane {
        final ComboBox<Printer> printer = new ComboBox<>();
        final Spinner<Integer> from;
        final Spinner<Integer> to;
        final Spinner<Integer> copies = spinner(1, 99, 1);

        Form(List<Printer> printers, Printer usual, int pages) {
            setHgap(10);
            setVgap(8);
            setPadding(new Insets(12));
            printer.getItems().setAll(printers);
            printer.setValue(usual == null && !printers.isEmpty() ? printers.getFirst() : usual);
            printer.setMaxWidth(260);
            printer.setConverter(new StringConverter<>() {
                @Override
                public String toString(Printer each) {
                    return each == null ? "" : each.getName();
                }

                @Override
                public Printer fromString(String name) {
                    return null;
                }
            });
            from = spinner(1, pages, 1);
            to = spinner(1, pages, pages);
            row(0, "Printer", printer);
            row(1, "From page", from);
            row(2, "To page", to);
            row(3, "Copies", copies);
        }

        private void row(int row, String words, javafx.scene.control.Control field) {
            Label label = new Label(words);
            label.setLabelFor(field);
            addRow(row, label, field);
        }

        private static Spinner<Integer> spinner(int least, int most, int now) {
            Spinner<Integer> spinner = new Spinner<>(least, most, now);
            spinner.setEditable(true);
            spinner.setPrefWidth(90);
            return spinner;
        }

        Choice choice() {
            int first = Math.min(from.getValue(), to.getValue());
            return new Choice(printer.getValue(), first, Math.max(from.getValue(), to.getValue()), copies.getValue());
        }
    }

    static void print(PageLayout layout, String name, Window owner, Consumer<String> say) {
        List<Printer> printers = new ArrayList<>(Printer.getAllPrinters());
        if (printers.isEmpty()) {
            say.accept("There's no printer on this computer. Save as PDF makes a file that can be printed on another one.");
            return;
        }
        Form form = new Form(printers, Printer.getDefaultPrinter(), layout.pages());
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Print");
        ButtonType print = new ButtonType("Print", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().setAll(print, ButtonType.CANCEL);
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != print) {
            return;
        }
        Choice choice = form.choice();
        say.accept("Printing\u2026");
        // The pages are as they are now, whatever's typed meanwhile.
        Thread.ofPlatform().name("dverba-printing").start(() -> {
            String said;
            try {
                said = print(layout, name, choice) ? "Sent to the printer." : "It couldn't be printed.";
            } catch (RuntimeException e) {
                said = "It couldn't be printed" + (e.getMessage() == null ? "." : ": " + e.getMessage());
            }
            String words = said;
            Platform.runLater(() -> say.accept(words));
        });
    }

    private static boolean print(PageLayout layout, String name, Choice choice) {
        PrinterJob job = PrinterJob.createPrinterJob(choice.printer());
        if (job == null) {
            return false;
        }
        job.getJobSettings().setJobName(name);
        job.getJobSettings().setCopies(choice.copies());
        PageSetup setup = layout.doc().page();
        Paper paper = paper(setup, choice.printer().getPrinterAttributes().getSupportedPapers());
        javafx.print.PageLayout on = choice.printer().createPageLayout(paper, setup.sideways() ? PageOrientation.LANDSCAPE : PageOrientation.PORTRAIT,
                Printer.MarginType.HARDWARE_MINIMUM);
        for (int page = choice.from(); page <= choice.to(); page++) {
            if (!job.printPage(on, placed(PaperPen.page(layout, page - 1), setup, paper, on))) {
                job.cancelJob();
                return false;
            }
        }
        return job.endJob();
    }

    /** The paper that's nearest in size. */
    static Paper paper(PageSetup setup, java.util.Collection<Paper> papers) {
        double wide = Math.min(setup.width(), setup.height());
        double high = Math.max(setup.width(), setup.height());
        return papers.stream().min(Comparator.comparingDouble(each -> Math.abs(each.getWidth() - wide) + Math.abs(each.getHeight() - high))).orElse(Paper.A4);
    }

    /** JavaFX starts at the printer's own margin, and the document has margins of its own. A page that's larger than the paper is made to fit. */
    private static Group placed(Group page, PageSetup setup, Paper paper, javafx.print.PageLayout on) {
        double wide = setup.sideways() ? paper.getHeight() : paper.getWidth();
        double high = setup.sideways() ? paper.getWidth() : paper.getHeight();
        double fit = Math.min(1, Math.min(wide / setup.width(), high / setup.height()));
        page.getTransforms().addAll(new Translate(-on.getLeftMargin(), -on.getTopMargin()), new Scale(fit > 0.99 ? 1 : fit, fit > 0.99 ? 1 : fit));
        return page;
    }
}
