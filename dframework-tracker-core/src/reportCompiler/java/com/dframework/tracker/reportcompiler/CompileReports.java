package com.dframework.tracker.reportcompiler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;

/**
 * Compiles every report design in a folder into a {@code .jasper} file, during the build.
 *
 * <p>Arguments: the folder of {@code .jrxml} files, and the folder to write to.
 */
public final class CompileReports {

    private CompileReports() {
    }

    public static void main(String[] args) throws IOException, JRException {
        Path from = Path.of(args[0]);
        Path to = Path.of(args[1]);
        Files.createDirectories(to);
        List<Path> designs;
        try (Stream<Path> files = Files.list(from)) {
            designs = files.filter(file -> file.getFileName().toString().endsWith(".jrxml")).sorted().toList();
        }
        for (Path design : designs) {
            String name = design.getFileName().toString().replace(".jrxml", ".jasper");
            JasperCompileManager.compileReportToFile(design.toString(), to.resolve(name).toString());
        }
        System.out.println("Compiled " + designs.size() + " report designs into " + to);
    }
}
