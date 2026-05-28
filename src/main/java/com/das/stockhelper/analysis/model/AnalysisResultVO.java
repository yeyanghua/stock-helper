package com.das.stockhelper.analysis.model;

import lombok.*;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisResultVO {
    private String dimension;
    private int score;
    private String summary;
    private List<Signal> signals;
    @Builder.Default
    private Map<String, Object> details = Map.of();
}
