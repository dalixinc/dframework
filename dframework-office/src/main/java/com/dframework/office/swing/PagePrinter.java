package com.dframework.office.swing;

import com.dframework.office.verba.PageSetup;
import com.dframework.office.verba.Pages;
import com.dframework.office.verba.PictureCache;
import com.dframework.office.verba.PictureCache.Ready;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.print.PageFormat;
import java.awt.print.Pageable;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

/** A document's pages, or a sheet's, for a printer. */
record PagePrinter(Pages layout) implements Pageable, Printable {

    /** How many pixels a point of a picture is printed with: 300 an inch. */
    private static final double FINE = 300 / 72.0;

    @Override
    public int getNumberOfPages() {
        return layout.pages();
    }

    @Override
    public PageFormat getPageFormat(int page) {
        PageSetup setup = layout.paper();
        boolean sideways = setup.width() > setup.height();
        Paper paper = new Paper();
        paper.setSize(Math.min(setup.width(), setup.height()), Math.max(setup.width(), setup.height()));
        paper.setImageableArea(0, 0, paper.getWidth(), paper.getHeight());   // the pages have margins of their own
        PageFormat format = new PageFormat();
        format.setPaper(paper);
        format.setOrientation(sideways ? PageFormat.LANDSCAPE : PageFormat.PORTRAIT);
        return format;
    }

    @Override
    public Printable getPrintable(int page) {
        return this;
    }

    /** Asks which printer, and prints as they are now, whatever's typed meanwhile. */
    static void print(Pages pages, String name, Consumer<String> say) {
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(name);
        job.setPageable(new PagePrinter(pages));
        if (!job.printDialog()) {
            return;
        }
        say.accept("Printing\u2026");
        Thread.ofPlatform().name("office-printing").start(() -> {
            String said;
            try {
                job.print();
                said = "Sent to the printer.";
            } catch (PrinterException | RuntimeException e) {
                said = "It couldn't be printed" + (e.getMessage() == null ? "." : ": " + e.getMessage());
            }
            String words = said;
            SwingUtilities.invokeLater(() -> say.accept(words));
        });
    }

    @Override
    public int print(Graphics graphics, PageFormat format, int page) {
        if (page >= layout.pages()) {
            return NO_SUCH_PAGE;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        layout.draw(page, new SwingPen(g, (data, wide, high) -> new Ready<>(PictureCache.once(data, wide * FINE, high * FINE))));
        g.dispose();
        return PAGE_EXISTS;
    }
}
