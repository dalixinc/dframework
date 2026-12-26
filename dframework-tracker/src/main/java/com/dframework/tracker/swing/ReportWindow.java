package com.dframework.tracker.swing;

import com.dframework.tracker.TrackerInfo;
import java.awt.Component;
import java.awt.Window;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.swing.JRViewer;

/** Shows a report in JasperReports' own viewer, which can print it, zoom, and save it as a web page and more. */
final class ReportWindow {

    private ReportWindow() {
    }

    static JDialog show(Component owner, String title, JasperPrint print) {
        Window window = owner == null ? null : SwingUtilities.getWindowAncestor(owner);
        JDialog dialog = new JDialog(window, title + " - " + TrackerInfo.NAME);
        dialog.setName("report");
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setContentPane(new JRViewer(print));
        dialog.setSize(960, 620);
        dialog.setLocationRelativeTo(window);
        dialog.setVisible(true);
        return dialog;
    }
}
