package com.das.stockhelper.analysis.model;

import lombok.*;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketData {
    private String stockCode;
    private String stockName;

    @Builder.Default
    private Map<String, Object> quoteData = Map.of();

    @Builder.Default
    private Map<String, Object> financialData = Map.of();

    @Builder.Default
    private List<Map<String, Object>> newsData = List.of();

    @Builder.Default
    private Map<String, Object> fundFlowData = Map.of();

    @Builder.Default
    private List<Map<String, Object>> technicalData = List.of();
}
