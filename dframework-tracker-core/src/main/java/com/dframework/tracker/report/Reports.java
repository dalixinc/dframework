package com.dframework.tracker.report;

import com.dframework.tracker.TrackerInfo;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperPrintManager;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import net.sf.jasperreports.engine.export.HtmlExporter;
import net.sf.jasperreports.engine.util.JRLoader;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleHtmlExporterOutput;
import net.sf.jasperreports.export.SimpleHtmlReportConfiguration;

/**
 * Fills Tracker Three's reports with JasperReports. The designs are compiled when Tracker Three is built, so showing
 * a report needs no Java compiler.
 */
public final class Reports {

    private Reports() {
    }

    /**
     * Fills a report.
     *
     * @param rows    its rows, each a map from a field's name to its value
     * @param options the options chosen, in words, printed under the title
     * @param printed when it was made, in words
     */
    public static JasperPrint fill(ReportKind kind, List<Map<String, ?>> rows, String options, String printed)
            throws JRException {
        JasperReport report;
        try (InputStream in = Reports.class.getResourceAsStream(kind.design() + ".jasper")) {
            if (in == null) {
                throw new JRException("The " + kind.title() + " report's design is missing.");
            }
            report = (JasperReport) JRLoader.loadObject(in);
        } catch (IOException e) {
            throw new JRException("Can't read the " + kind.title() + " report's design.", e);
        }
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("ReportTitle", kind.title());
        parameters.put("Options", options);
        parameters.put("Printed", printed);
        parameters.put("MadeBy", TrackerInfo.NAME);
        List<Map<String, ?>> keyed = new ArrayList<>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = new HashMap<>(rows.get(i));
            row.putIfAbsent("Key", String.valueOf(i + 1));
            keyed.add(row);
        }
        JasperPrint print = JasperFillManager.fillReport(report, parameters, new JRMapCollectionDataSource(keyed));
        print.setName(kind.design());
        return print;
    }

    /** Saves a report as a web page. */
    public static void saveHtml(JasperPrint print, Path file) throws JRException {
        JasperExportManager.exportReportToHtmlFile(print, file.toString());
    }

    /** A report's pages as PNG pictures, for a view that can't draw Swing. */
    /**
     * The report as one web page, with its pictures inside it, for the web version's Save as web page: one file
     * to download, where {@link #saveHtml} writes a folder of pictures beside the page.
     */
    public static String html(JasperPrint print) throws JRException {
        StringBuilder out = new StringBuilder();
        HtmlExporter exporter = new HtmlExporter();
        exporter.setExporterInput(new SimpleExporterInput(print));
        SimpleHtmlExporterOutput output = new SimpleHtmlExporterOutput(out);
        exporter.setExporterOutput(output);
        SimpleHtmlReportConfiguration configuration = new SimpleHtmlReportConfiguration();
        configuration.setEmbedImage(true);
        exporter.setConfiguration(configuration);
        exporter.exportReport();
        return out.toString();
    }

    public static List<byte[]> pages(JasperPrint print, float zoom) throws JRException {
        List<byte[]> pages = new ArrayList<>();
        for (int i = 0; i < print.getPages().size(); i++) {
            BufferedImage image = (BufferedImage) JasperPrintManager.printPageToImage(print, i, zoom);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try {
                ImageIO.write(image, "png", bytes);
            } catch (IOException e) {
                throw new JRException("Can't draw page " + (i + 1), e);
            }
            pages.add(bytes.toByteArray());
        }
        return pages;
    }

    /**
     * Starts JasperReports in the background, by filling an empty report, so the first report someone asks for
     * doesn't wait for it. Its first start takes some seconds.
     */
    public static void warmUp() {
        Thread thread = new Thread(() -> {
            try {
                pages(fill(ReportKind.CUSTOMERS, List.of(), "", ""), 0.1f);
            } catch (JRException | RuntimeException e) {
                // Only a head start: the report itself will say what's wrong.
            }
        }, "tracker-three-reports");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    /** Prints a report, asking where first. */
    public static boolean print(JasperPrint print) throws JRException {
        return JasperPrintManager.printReport(print, true);
    }
}
