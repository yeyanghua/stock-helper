package com.das.stockhelper.datasource.config;

import com.das.stockhelper.analysis.engine.PluginRegistry;
import com.das.stockhelper.analysis.plugin.DataSourcePlugin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import jakarta.annotation.PostConstruct;

import java.util.List;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class DataSourceConfig {

    private final PluginRegistry pluginRegistry;
    private final List<DataSourcePlugin> dataSourcePlugins;

    @PostConstruct
    public void registerPlugins() {
        for (DataSourcePlugin plugin : dataSourcePlugins) {
            pluginRegistry.registerDataSourcePlugin(plugin);
            log.info("注册数据源插件: {} [{}]", plugin.name(), plugin.dataType());
        }
    }
}
