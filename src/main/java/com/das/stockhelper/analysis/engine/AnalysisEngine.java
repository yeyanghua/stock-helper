package com.das.stockhelper.analysis.engine;

import com.das.stockhelper.analysis.model.AnalysisResultVO;
import com.das.stockhelper.analysis.model.MarketData;
import com.das.stockhelper.analysis.plugin.AnalysisPlugin;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AnalysisEngine {

    private final PluginRegistry pluginRegistry;

    public AnalysisEngine(PluginRegistry pluginRegistry) {
        this.pluginRegistry = pluginRegistry;
    }

    public List<AnalysisResultVO> analyze(String stockCode, MarketData marketData) {
        return pluginRegistry.getAllAnalysisPlugins().stream()
                .map(plugin -> plugin.analyze(stockCode, marketData))
                .toList();
    }

    public int calculateTotalScore(String stockCode, MarketData marketData) {
        List<AnalysisPlugin> plugins = pluginRegistry.getAllAnalysisPlugins();
        int weightedSum = 0;
        int totalWeight = 0;

        for (AnalysisPlugin plugin : plugins) {
            AnalysisResultVO result = plugin.analyze(stockCode, marketData);
            weightedSum += result.getScore() * plugin.weight();
            totalWeight += plugin.weight();
        }

        if (totalWeight == 0) return 0;
        return Math.round((float) weightedSum / totalWeight);
    }

    public String getOperationAdvice(int totalScore) {
        if (totalScore > 75) return "偏多";
        if (totalScore >= 50) return "观望";
        return "偏空";
    }
}
