package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.ReportDefinition;
import mx.com.bienestarpos.model.ReportFilter;
import mx.com.bienestarpos.model.ReportFilterOption;
import mx.com.bienestarpos.model.ReportRow;

import java.util.List;

public interface ReportDao {
    List<ReportRow> query(ReportDefinition definition, ReportFilter filter);
    List<ReportFilterOption> categories();
    List<ReportFilterOption> subcategories(long categoryId);
    List<ReportFilterOption> users();
    List<ReportFilterOption> products();
    String businessName();
}
