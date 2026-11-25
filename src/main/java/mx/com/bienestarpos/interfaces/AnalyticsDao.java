package mx.com.bienestarpos.interfaces;

import mx.com.bienestarpos.model.AnalyticsFilter;
import mx.com.bienestarpos.model.AnalyticsRawData;

public interface AnalyticsDao {
    AnalyticsRawData load(AnalyticsFilter filter);
}
