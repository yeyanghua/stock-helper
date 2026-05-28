package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "stock_fund_flow", uniqueConstraints = {
        @UniqueConstraint(name = "uk_code_date", columnNames = {"code", "tradeDate"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockFundFlow extends BaseEntity {

    @Column(nullable = false, length = 10)
    private String code;

    @Column(nullable = false)
    private LocalDate tradeDate;

    @Column(name = "north_flow", precision = 18, scale = 2)
    private BigDecimal northFlow;

    @Column(name = "dragon_tiger", columnDefinition = "TEXT")
    private String dragonTiger;

    @Column(name = "margin_balance", precision = 18, scale = 2)
    private BigDecimal marginBalance;

    @Column(name = "block_trade", columnDefinition = "TEXT")
    private String blockTrade;

    @Column(name = "unlock_schedule", columnDefinition = "TEXT")
    private String unlockSchedule;
}
