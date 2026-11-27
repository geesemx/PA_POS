package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.ReportDao;
import mx.com.bienestarpos.model.GeneratedReport;
import mx.com.bienestarpos.model.ReportDefinition;
import mx.com.bienestarpos.model.ReportFilter;
import mx.com.bienestarpos.model.ReportRow;
import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.util.ReportCsvExporter;
import net.sf.jasperreports.engine.DefaultJasperReportsContext;
import net.sf.jasperreports.engine.design.JasperDesign;
import net.sf.jasperreports.engine.xml.JRXmlLoader;
import net.sf.jasperreports.jdt.JRJdtCompiler;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ReportService {
    private static final Logger LOGGER = Logger.getLogger(ReportService.class.getName());
    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private final ReportDao dao;
    private final Map<ReportDefinition, JasperReport> compiled = new ConcurrentHashMap<>();

    public ReportService(ReportDao dao) { this.dao = java.util.Objects.requireNonNull(dao); }

    public GeneratedReport generate(ReportDefinition definition, ReportFilter filter) {
        AccessControlService.require(Permission.REPORTS);
        if (definition == null) throw new IllegalArgumentException("Selecciona un reporte.");
        validate(filter);
        List<ReportRow> rows;
        try {
            rows = dao.query(definition, filter);
        } catch (RuntimeException exception) {
            LOGGER.log(Level.SEVERE, "Report SQL query failed: report=" + definition.id() + ", resource=" + definition.queryPath()
                    + ", filters=" + filterSummary(filter), exception);
            throw new IllegalStateException("No se pudieron consultar los datos del reporte «" + definition.title() + "».", exception);
        }
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("P_REPORT_TITLE", definition.title());
        try {
            parameters.put("P_BUSINESS_NAME", dao.businessName());
        } catch (RuntimeException exception) {
            LOGGER.log(Level.SEVERE, "Report business settings lookup failed: report=" + definition.id(), exception);
            throw new IllegalStateException("No se pudo cargar la configuración del negocio para el reporte.", exception);
        }
        parameters.put("P_PERIOD_LABEL", periodLabel(filter));
        parameters.put("P_GENERATED_AT", LocalDateTime.now().format(DISPLAY_TIME));
        parameters.put("P_SHOW_TOTAL", definition != ReportDefinition.GENERAL_STATISTICS);
        try {
            JasperPrint document = JasperFillManager.fillReport(compile(definition), parameters, new JRBeanCollectionDataSource(rows));
            return new GeneratedReport(definition, document, rows);
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE, "Report fill failed: report=" + definition.id() + ", template=" + definition.templatePath()
                    + ", sql=" + definition.queryPath() + ", rows=" + rows.size() + ", parameterNames=" + parameters.keySet(), exception);
            throw new IllegalStateException("No se pudo preparar el reporte «" + definition.title() + "».", exception);
        }
    }

    public byte[] exportPdf(GeneratedReport report) {
        AccessControlService.require(Permission.REPORTS);
        if (report == null) throw new IllegalArgumentException("Genera un reporte antes de exportar a PDF.");
        try { return JasperExportManager.exportReportToPdf(report.document()); }
        catch (Exception exception) {
            LOGGER.log(Level.SEVERE, "Report PDF export failed: report=" + report.definition().id(), exception);
            throw new IllegalStateException("No se pudo generar el PDF del reporte.", exception);
        }
    }

    public byte[] exportCsv(GeneratedReport report) {
        AccessControlService.require(Permission.REPORTS);
        return ReportCsvExporter.export(report);
    }

    JasperReport compile(ReportDefinition definition) {
        JasperReport existing = compiled.get(definition);
        if (existing != null) return existing;
        try (var input = getClass().getResourceAsStream(definition.templatePath())) {
            if (input == null) throw new IllegalStateException("No se encontró la plantilla JRXML " + definition.templatePath());
            var context = DefaultJasperReportsContext.getInstance();
            JasperDesign design = JRXmlLoader.load(input);
            JasperReport report = new JRJdtCompiler(context).compileReport(design);
            JasperReport prior = compiled.putIfAbsent(definition, report);
            return prior == null ? report : prior;
        } catch (Exception exception) {
            LOGGER.log(Level.SEVERE, "JRXML compilation failed: report=" + definition.id() + ", resource=" + definition.templatePath(), exception);
            throw new IllegalStateException("No se pudo compilar la plantilla JasperReports «" + definition.title() + "».", exception);
        }
    }

    private String filterSummary(ReportFilter filter) {
        if (filter == null) return "none";
        return "from=" + filter.fromDate() + ", to=" + filter.toDate() + ", categoryId=" + filter.categoryId()
                + ", subcategoryId=" + filter.subcategoryId() + ", userId=" + filter.userId()
                + ", productId=" + filter.productId() + ", paymentMethod=" + filter.paymentMethod()
                + ", limit=" + filter.limit();
    }

    private void validate(ReportFilter filter) {
        if (filter == null) return;
        if (filter.fromDate() != null && filter.toDate() != null && filter.fromDate().isAfter(filter.toDate())) throw new IllegalArgumentException("La fecha inicial no puede ser posterior a la fecha final.");
        if (filter.categoryId() != null && filter.categoryId() <= 0 || filter.subcategoryId() != null && filter.subcategoryId() <= 0 || filter.userId() != null && filter.userId() <= 0 || filter.productId() != null && filter.productId() <= 0) throw new IllegalArgumentException("Los filtros seleccionados no son válidos.");
        if (filter.limit() != null && (filter.limit() < 1 || filter.limit() > 1000)) throw new IllegalArgumentException("El límite debe estar entre 1 y 1000.");
    }

    private String periodLabel(ReportFilter filter) {
        if (filter == null || filter.fromDate() == null && filter.toDate() == null) return "Todos los periodos";
        LocalDate from = filter.fromDate(), to = filter.toDate();
        if (from == null) return "Hasta " + to.format(DISPLAY_DATE);
        if (to == null) return "Desde " + from.format(DISPLAY_DATE);
        return from.format(DISPLAY_DATE) + " — " + to.format(DISPLAY_DATE);
    }
}
