package com.das.stockhelper.analysis.plugin;

import com.das.stockhelper.analysis.model.AnalysisResultVO;
import com.das.stockhelper.analysis.model.MarketData;

public interface AnalysisPlugin {
    String name();
    String dimension();
    AnalysisResultVO analyze(String stockCode, MarketData data);
    int weight();
}
