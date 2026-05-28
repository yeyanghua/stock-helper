package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "stock_daily", uniqueConstraints = {
        @UniqueConstraint(name = "uk_code_date", columnNames = {"code", "tradeDate"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockDaily extends BaseEntity {

    @Column(nullable = false, length = 10)
    private String code;

    @Column(nullable = false)
    private LocalDate tradeDate;

    @Column(name = "open_price", precision = 10, scale = 2)
    private BigDecimal openPrice;

    @Column(name = "close_price", precision = 10, scale = 2)
    private BigDecimal closePrice;

    @Column(name = "high_price", precision = 10, scale = 2)
    private BigDecimal highPrice;

    @Column(name = "low_price", precision = 10, scale = 2)
    private BigDecimal lowPrice;

    private Long volume;

    private BigDecimal amount;

    private BigDecimal turnover;
}
