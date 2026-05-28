package com.das.stockhelper.analysis.plugin.impl;

import com.das.stockhelper.analysis.model.*;
import com.das.stockhelper.analysis.plugin.AnalysisPlugin;
import com.das.stockhelper.entity.StockFundFlow;
import com.das.stockhelper.entity.StockNews;
import com.das.stockhelper.repository.StockFundFlowRepository;
import com.das.stockhelper.repository.StockNewsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class NewsFundPlugin implements AnalysisPlugin {

    private final StockNewsRepository newsRepository;
    private final StockFundFlowRepository fundFlowRepository;

    @Override
    public String name() { return "消息面/资金面分析"; }

    @Override
    public String dimension() { return "NEWS_FUND"; }

    @Override
    public int weight() { return 30; }

    @Override
    public AnalysisResultVO analyze(String stockCode, MarketData data) {
        var signals = new ArrayList<Signal>();
        var details = new HashMap<String, Object>();
        int score = 50;

        Map<String, Object> fundData = data.getFundFlowData();
        if (fundData.isEmpty()) {
            var fundFlow = fundFlowRepository.findTopByCodeOrderByTradeDateDesc(stockCode);
            if (fundFlow.isPresent()) {
                fundData = convertFundFlowToMap(fundFlow.get());
            }
        }

        if (!fundData.isEmpty()) {
            double northFlow = getDouble(fundData, "northFlow");
            int northFlowDays = getInt(fundData, "northFlowDays");
            if (northFlow > 0 && northFlowDays >= 3) {
                score += 15;
                signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.STRONG)
                        .dimension(dimension()).description("北向连续" + northFlowDays + "日净流入").build());
            } else if (northFlow < 0 && northFlowDays <= -3) {
                score -= 10;
                signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("北向连续净流出").build());
            }
            details.put("northFlow", northFlow);

            boolean hasUnlock = getBool(fundData, "hasUnlock");
            double unlockAmount = getDouble(fundData, "unlockAmount");
            if (hasUnlock && unlockAmount > 0) {
                score -= 10;
                signals.add(Signal.builder().type(SignalType.WARNING).strength(SignalStrength.STRONG)
                        .dimension(dimension()).description("即将解禁" + formatAmount(unlockAmount)).build());
            }

            double discount = getDouble(fundData, "blockTradeDiscount");
            if (discount > 0.05) {
                score -= 10;
                signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("大宗交易折价" + String.format("%.1f%%", discount * 100)).build());
            }
        }

        List<Map<String, Object>> newsData = data.getNewsData();
        if (newsData.isEmpty()) {
            var dbNews = newsRepository.findTop20ByCodeOrderByPublishDateDesc(stockCode);
            if (!dbNews.isEmpty()) {
                newsData = convertNewsToMapList(dbNews);
            }
        }

        if (!newsData.isEmpty()) {
            double avgSentiment = newsData.stream()
                    .mapToDouble(n -> getDouble(n, "sentimentScore"))
                    .filter(s -> s != 0)
                    .average().orElse(0);

            if (avgSentiment > 0.3) {
                score += 10;
                signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("新闻情感偏正面").build());
            } else if (avgSentiment < -0.3) {
                score -= 10;
                signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("新闻情感偏负面").build());
            }
            details.put("avgSentiment", avgSentiment);
            details.put("newsCount", newsData.size());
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
        long warnings = signals.stream().filter(s -> s.getType() == SignalType.WARNING).count();
        if (score >= 65) return "消息面/资金面偏多，" + bullish + "项利好";
        if (score >= 45) return "消息面/资金面中性";
        return "消息面/资金面偏空，" + bearish + "项利空/" + warnings + "项风险";
    }

    private String formatAmount(double amount) {
        if (amount >= 1_0000_0000) return String.format("%.1f亿", amount / 1_0000_0000);
        if (amount >= 1_0000) return String.format("%.1f万", amount / 1_0000);
        return String.format("%.0f", amount);
    }

    private double getDouble(Map<String, Object> data, String key) {
        Object val = data.get(key);
        if (val == null) return 0;
        if (val instanceof Number n) return n.doubleValue();
        try { return Double.parseDouble(val.toString()); }
        catch (NumberFormatException e) { return 0; }
    }

    private int getInt(Map<String, Object> data, String key) {
        return (int) getDouble(data, key);
    }

    private boolean getBool(Map<String, Object> data, String key) {
        Object val = data.get(key);
        if (val instanceof Boolean b) return b;
        return false;
    }

    private Map<String, Object> convertFundFlowToMap(StockFundFlow flow) {
        var map = new HashMap<String, Object>();
        if (flow.getNorthFlow() != null) map.put("northFlow", flow.getNorthFlow().doubleValue());
        if (flow.getMarginBalance() != null) map.put("marginBalance", flow.getMarginBalance().doubleValue());
        return map;
    }

    private List<Map<String, Object>> convertNewsToMapList(List<StockNews> newsList) {
        return newsList.stream().map(n -> {
            Map<String, Object> map = new HashMap<>();
            map.put("title", n.getTitle());
            if (n.getSentimentScore() != null) map.put("sentimentScore", n.getSentimentScore().doubleValue());
            return map;
        }).toList();
    }
}
