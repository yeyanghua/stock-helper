package com.das.stockhelper.analysis.engine;

import com.das.stockhelper.analysis.plugin.AnalysisPlugin;
import com.das.stockhelper.analysis.plugin.DataSourcePlugin;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Component
public class PluginRegistry {

    private final Map<String, List<AnalysisPlugin>> analysisPlugins = new ConcurrentHashMap<>();
    private final Map<String, List<DataSourcePlugin>> dataSourcePlugins = new ConcurrentHashMap<>();

    public void registerAnalysisPlugin(AnalysisPlugin plugin) {
        analysisPlugins.computeIfAbsent(plugin.dimension(), k -> new ArrayList<>()).add(plugin);
    }

    public void registerDataSourcePlugin(DataSourcePlugin plugin) {
        dataSourcePlugins.computeIfAbsent(plugin.dataType(), k -> new ArrayList<>()).add(plugin);
    }

    public List<AnalysisPlugin> getAnalysisPluginsByDimension(String dimension) {
        return analysisPlugins.getOrDefault(dimension, List.of());
    }

    public List<DataSourcePlugin> getDataSourcePluginsByType(String dataType) {
        return dataSourcePlugins.getOrDefault(dataType, List.of());
    }

    public List<AnalysisPlugin> getAllAnalysisPlugins() {
        return analysisPlugins.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toList());
    }

    public List<DataSourcePlugin> getAllDataSourcePlugins() {
        return dataSourcePlugins.values().stream()
                .flatMap(List::stream)
                .collect(Collectors.toList());
    }
}
