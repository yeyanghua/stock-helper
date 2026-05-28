package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "analysis_result", uniqueConstraints = {
        @UniqueConstraint(name = "uk_code_date", columnNames = {"code", "analysisDate"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisResult extends BaseEntity {

    @Column(nullable = false, length = 10)
    private String code;

    @Column(nullable = false)
    private LocalDate analysisDate;

    @Column(name = "total_score")
    private Integer totalScore;

    @Column(name = "operation_advice", length = 20)
    private String operationAdvice;

    @Column(name = "fundamental_score")
    private Integer fundamentalScore;

    @Column(name = "technical_score")
    private Integer technicalScore;

    @Column(name = "news_fund_score")
    private Integer newsFundScore;

    @Column(name = "signals_json", columnDefinition = "JSON")
    private String signalsJson;

    @Column(name = "llm_report", columnDefinition = "TEXT")
    private String llmReport;
}
