package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "stock_financial", uniqueConstraints = {
        @UniqueConstraint(name = "uk_code_report", columnNames = {"code", "reportDate"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockFinancial extends BaseEntity {

    @Column(nullable = false, length = 10)
    private String code;

    @Column(nullable = false)
    private LocalDate reportDate;

    private BigDecimal pe;
    private BigDecimal pb;
    private BigDecimal roe;

    @Column(name = "revenue_growth")
    private BigDecimal revenueGrowth;

    @Column(name = "net_profit_growth")
    private BigDecimal netProfitGrowth;

    @Column(name = "debt_ratio")
    private BigDecimal debtRatio;

    @Column(name = "dividend_yield")
    private BigDecimal dividendYield;
}
