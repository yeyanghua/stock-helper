package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "stock_basic")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockBasic extends BaseEntity {

    @Column(nullable = false, length = 10, unique = true)
    private String code;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(length = 50)
    private String industry;

    @Column(name = "list_date")
    private LocalDate listDate;
}
