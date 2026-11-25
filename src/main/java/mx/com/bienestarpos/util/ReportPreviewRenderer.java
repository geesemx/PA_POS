package mx.com.bienestarpos.util;

import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.export.JRGraphics2DExporter;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleGraphics2DExporterOutput;
import net.sf.jasperreports.export.SimpleGraphics2DReportConfiguration;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Renders report pages for JavaFX ImageViews without embedding a Swing viewer. */
public final class ReportPreviewRenderer {
    private ReportPreviewRenderer() { }

    public static List<byte[]> renderPngPages(JasperPrint report, float zoom) {
        if (report == null || zoom <= 0 || zoom > 2) throw new IllegalArgumentException("El documento o el zoom del reporte no son válidos.");
        List<byte[]> pages = new ArrayList<>();
        for (int pageIndex = 0; pageIndex < report.getPages().size(); pageIndex++) {
            int width = Math.max(1, Math.round(report.getPageWidth() * zoom));
            int height = Math.max(1, Math.round(report.getPageHeight() * zoom));
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            try {
                graphics.setColor(Color.WHITE); graphics.fillRect(0, 0, width, height);
                JRGraphics2DExporter exporter = new JRGraphics2DExporter();
                exporter.setExporterInput(new SimpleExporterInput(report));
                SimpleGraphics2DExporterOutput output = new SimpleGraphics2DExporterOutput(); output.setGraphics2D(graphics);
                exporter.setExporterOutput(output);
                SimpleGraphics2DReportConfiguration configuration = new SimpleGraphics2DReportConfiguration();
                configuration.setPageIndex(pageIndex); configuration.setZoomRatio(zoom); configuration.setWhitePageBackground(true);
                exporter.setConfiguration(configuration); exporter.exportReport();
                try (ByteArrayOutputStream bytes = new ByteArrayOutputStream()) { ImageIO.write(image, "png", bytes); pages.add(bytes.toByteArray()); }
            } catch (Exception exception) { throw new IllegalStateException("No se pudo renderizar la página " + (pageIndex + 1) + " del reporte.", exception); }
            finally { graphics.dispose(); }
        }
        return List.copyOf(pages);
    }
}
