package com.das.stockhelper.analysis.model;

import lombok.*;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Signal {
    private SignalType type;
    private SignalStrength strength;
    private String dimension;
    private String description;
    @Builder.Default
    private Map<String, Object> details = Map.of();
}
