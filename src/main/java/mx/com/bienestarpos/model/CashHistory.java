package mx.com.bienestarpos.model;

import java.util.List;

public record CashHistory(List<CashXReport> xReports, List<CashZReport> zReports) {
    public CashHistory { xReports=List.copyOf(xReports);zReports=List.copyOf(zReports); }
}
