package com.das.stockhelper.analysis.plugin.impl;

import com.das.stockhelper.analysis.model.*;
import com.das.stockhelper.analysis.plugin.AnalysisPlugin;
import com.das.stockhelper.entity.StockFinancial;
import com.das.stockhelper.repository.StockFinancialRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class FundamentalPlugin implements AnalysisPlugin {

    private final StockFinancialRepository financialRepository;

    @Override
    public String name() { return "基本面分析"; }

    @Override
    public String dimension() { return "FUNDAMENTAL"; }

    @Override
    public int weight() { return 30; }

    @Override
    public AnalysisResultVO analyze(String stockCode, MarketData data) {
        var signals = new ArrayList<Signal>();
        var details = new HashMap<String, Object>();
        int score = 50;

        Map<String, Object> finData = data.getFinancialData();
        if (finData.isEmpty()) {
            var financial = financialRepository.findTopByCodeOrderByReportDateDesc(stockCode);
            if (financial.isPresent()) {
                finData = convertToMap(financial.get());
            }
        }

        if (finData.isEmpty()) {
            return AnalysisResultVO.builder()
                    .dimension(dimension())
                    .score(50)
                    .summary("无财务数据")
                    .signals(List.of())
                    .build();
        }

        double pe = getDouble(finData, "pe");
        double industryPe = getDouble(finData, "industryPe");
        if (pe > 0) {
            if (industryPe > 0 && pe < industryPe * 0.7) {
                score += 10;
                signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("PE低于行业均值30%").build());
            } else if (pe > 60) {
                score -= 10;
                signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("PE偏高(" + String.format("%.1f", pe) + ")").build());
            }
            details.put("pe", pe);
        }

        double roe = getDouble(finData, "roe");
        if (roe > 0) {
            if (roe > 0.15) {
                score += 10;
                signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.STRONG)
                        .dimension(dimension()).description("ROE > 15%").build());
            } else if (roe < 0.05) {
                score -= 10;
                signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("ROE偏低").build());
            }
            details.put("roe", roe);
        }

        double revenueGrowth = getDouble(finData, "revenueGrowth");
        if (revenueGrowth > 0.20) {
            score += 10;
            signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.MODERATE)
                    .dimension(dimension()).description("营收增长>20%").build());
        } else if (revenueGrowth < -0.10) {
            score -= 10;
            signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                    .dimension(dimension()).description("营收负增长").build());
        }

        double profitGrowth = getDouble(finData, "netProfitGrowth");
        if (profitGrowth > 0.20) {
            score += 10;
            signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.MODERATE)
                    .dimension(dimension()).description("净利润增长>20%").build());
        } else if (profitGrowth < -0.10) {
            score -= 10;
            signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                    .dimension(dimension()).description("净利润负增长").build());
        }

        double debtRatio = getDouble(finData, "debtRatio");
        if (debtRatio > 0.70) {
            score -= 15;
            signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.STRONG)
                    .dimension(dimension()).description("负债率>70%").build());
        } else if (debtRatio < 0.40) {
            score += 5;
        }

        double dividendYield = getDouble(finData, "dividendYield");
        if (dividendYield > 0.03) {
            score += 5;
            signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.WEAK)
                    .dimension(dimension()).description("股息率>3%").build());
        }

        score = Math.max(0, Math.min(100, score));

        return AnalysisResultVO.builder()
                .dimension(dimension())
                .score(score)
                .summary(generateSummary(score, signals))
                .signals(signals)
                .details(details)
                .build();
    }

    private String generateSummary(int score, List<Signal> signals) {
        long bullish = signals.stream().filter(s -> s.getType() == SignalType.BULLISH).count();
        long bearish = signals.stream().filter(s -> s.getType() == SignalType.BEARISH).count();
        if (score >= 70) return "基本面良好，" + bullish + "项利好";
        if (score >= 50) return "基本面一般，" + bullish + "项利好/" + bearish + "项利空";
        return "基本面偏弱，" + bearish + "项利空";
    }

    private double getDouble(Map<String, Object> data, String key) {
        Object val = data.get(key);
        if (val == null) return 0;
        if (val instanceof Number n) return n.doubleValue();
        try { return Double.parseDouble(val.toString()); }
        catch (NumberFormatException e) { return 0; }
    }

    private Map<String, Object> convertToMap(StockFinancial fin) {
        var map = new HashMap<String, Object>();
        if (fin.getPe() != null) map.put("pe", fin.getPe().doubleValue());
        if (fin.getPb() != null) map.put("pb", fin.getPb().doubleValue());
        if (fin.getRoe() != null) map.put("roe", fin.getRoe().doubleValue());
        if (fin.getRevenueGrowth() != null) map.put("revenueGrowth", fin.getRevenueGrowth().doubleValue());
        if (fin.getNetProfitGrowth() != null) map.put("netProfitGrowth", fin.getNetProfitGrowth().doubleValue());
        if (fin.getDebtRatio() != null) map.put("debtRatio", fin.getDebtRatio().doubleValue());
        if (fin.getDividendYield() != null) map.put("dividendYield", fin.getDividendYield().doubleValue());
        return map;
    }
}
