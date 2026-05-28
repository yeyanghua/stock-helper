package com.das.stockhelper.datasource.model;

import lombok.*;
import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuoteData {
    private String code;
    private String name;
    private BigDecimal currentPrice;
    private BigDecimal changePercent;
    private BigDecimal changeAmount;
    private BigDecimal openPrice;
    private BigDecimal highPrice;
    private BigDecimal lowPrice;
    private BigDecimal closePrice;
    private Long volume;
    private BigDecimal amount;
}
