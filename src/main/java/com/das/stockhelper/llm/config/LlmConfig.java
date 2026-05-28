package com.das.stockhelper.llm.config;

import org.springframework.context.annotation.Configuration;

@Configuration
public class LlmConfig {
    // LlmClient 通过 @ConditionalOnProperty 自动注入
    // 扩展时添加新的 provider 实现即可
}
