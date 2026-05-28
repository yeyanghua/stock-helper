package com.das.stockhelper.analysis.config;

import com.das.stockhelper.analysis.engine.PluginRegistry;
import com.das.stockhelper.analysis.plugin.AnalysisPlugin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import jakarta.annotation.PostConstruct;

import java.util.List;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class AnalysisConfig {

    private final PluginRegistry pluginRegistry;
    private final List<AnalysisPlugin> analysisPlugins;

    @PostConstruct
    public void registerPlugins() {
        for (AnalysisPlugin plugin : analysisPlugins) {
            pluginRegistry.registerAnalysisPlugin(plugin);
            log.info("注册分析插件: {} [{}] weight={}", plugin.name(), plugin.dimension(), plugin.weight());
        }
    }
}
