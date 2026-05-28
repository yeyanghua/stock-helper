package com.das.stockhelper.analysis.plugin.impl;

import com.das.stockhelper.analysis.model.*;
import com.das.stockhelper.analysis.plugin.AnalysisPlugin;
import com.das.stockhelper.entity.StockDaily;
import com.das.stockhelper.repository.StockDailyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class TechnicalPlugin implements AnalysisPlugin {

    private final StockDailyRepository dailyRepository;

    @Override
    public String name() { return "技术面分析"; }

    @Override
    public String dimension() { return "TECHNICAL"; }

    @Override
    public int weight() { return 25; }

    @Override
    @SuppressWarnings("unchecked")
    public AnalysisResultVO analyze(String stockCode, MarketData data) {
        var signals = new ArrayList<Signal>();
        var details = new HashMap<String, Object>();
        int score = 50;

        List<Map<String, Object>> dailyList = List.of();

        if (!data.getTechnicalData().isEmpty()) {
            Object dailyObj = data.getTechnicalData().get(0).get("dailyList");
            if (dailyObj instanceof List<?> list) {
                dailyList = (List<Map<String, Object>>) list;
            }
        }

        if (dailyList.isEmpty()) {
            List<StockDaily> dbDaily = dailyRepository.findTop60ByCodeOrderByTradeDateDesc(stockCode);
            if (dbDaily.isEmpty()) {
                return AnalysisResultVO.builder()
                        .dimension(dimension())
                        .score(50)
                        .summary("无技术面数据")
                        .signals(List.of())
                        .build();
            }
            dailyList = dbDaily.stream().map(d -> {
                Map<String, Object> map = new HashMap<>();
                map.put("closePrice", d.getClosePrice() != null ? d.getClosePrice().doubleValue() : 0);
                map.put("volume", d.getVolume() != null ? d.getVolume() : 0);
                return map;
            }).toList();
        }

        List<Double> closePrices = dailyList.stream()
                .map(m -> m.get("closePrice"))
                .filter(v -> v instanceof Number)
                .map(v -> ((Number) v).doubleValue())
                .toList();

        if (closePrices.size() >= 20) {
            double ma5 = calculateMA(closePrices, 5);
            double ma10 = calculateMA(closePrices, 10);
            double ma20 = calculateMA(closePrices, 20);
            details.put("ma5", ma5);
            details.put("ma10", ma10);
            details.put("ma20", ma20);

            if (ma5 > ma10 && ma10 > ma20) {
                score += 15;
                signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.STRONG)
                        .dimension(dimension()).description("均线多头排列").build());
            } else if (ma5 < ma10 && ma10 < ma20) {
                score -= 15;
                signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.STRONG)
                        .dimension(dimension()).description("均线空头排列").build());
            }
        }

        if (closePrices.size() >= 26) {
            double ema12 = calculateEMA(closePrices, 12);
            double ema26 = calculateEMA(closePrices, 26);
            double dif = ema12 - ema26;
            details.put("dif", dif);

            if (dif > 0) {
                score += 10;
                signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("MACD多头").build());
            } else {
                score -= 10;
                signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("MACD空头").build());
            }
        }

        if (closePrices.size() >= 14) {
            double rsi = calculateRSI(closePrices, 14);
            details.put("rsi", rsi);
            if (rsi > 70) {
                score -= 10;
                signals.add(Signal.builder().type(SignalType.WARNING).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("RSI超买(" + String.format("%.1f", rsi) + ")").build());
            } else if (rsi < 30) {
                score += 10;
                signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("RSI超卖(" + String.format("%.1f", rsi) + ")").build());
            }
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
        if (score >= 65) return "技术面偏多，" + bullish + "项看多信号";
        if (score >= 40) return "技术面中性，多空交织";
        return "技术面偏空，" + bearish + "项看空信号";
    }

    private double calculateMA(List<Double> prices, int period) {
        if (prices.size() < period) return 0;
        return prices.subList(prices.size() - period, prices.size())
                .stream().mapToDouble(d -> d).average().orElse(0);
    }

    private double calculateEMA(List<Double> prices, int period) {
        double multiplier = 2.0 / (period + 1);
        double ema = prices.get(0);
        for (int i = 1; i < prices.size(); i++) {
            ema = (prices.get(i) - ema) * multiplier + ema;
        }
        return ema;
    }

    private double calculateRSI(List<Double> prices, int period) {
        double gains = 0, losses = 0;
        int count = Math.min(period, prices.size() - 1);
        if (count == 0) return 50;
        for (int i = prices.size() - count; i < prices.size(); i++) {
            double change = prices.get(i) - prices.get(i - 1);
            if (change > 0) gains += change;
            else losses -= change;
        }
        if (losses == 0) return 100;
        double rs = (gains / count) / (losses / count);
        return 100 - (100 / (1 + rs));
    }
}
