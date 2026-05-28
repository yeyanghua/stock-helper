package com.das.stockhelper.analysis.plugin;

import com.das.stockhelper.analysis.model.MarketData;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

public interface DataSourcePlugin {
    String name();
    String dataType();
    MarketData fetch(String stockCode);
    default void schedule(ScheduledTaskRegistrar registrar) {
        // 默认不注册定时任务，子类按需覆盖
    }
}
