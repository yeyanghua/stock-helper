# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**stock-helper** — A股综合分析助手，基于 Spring Boot 3.5.14 + Thymeleaf 构建。通过基本面、技术面、消息面/资金面三维度分析，综合评分并生成操作建议，LLM 辅助解读。使用插件式架构，新增分析维度或数据源只需实现接口 + @Component。

使用 `a-stock-data` skill 可获取 A 股全栈数据（行情、研报、信号、资金面、新闻、公告等）。

## Build & Run Commands

```bash
# Build
./mvnw clean package

# Run (requires MySQL running)
./mvnw spring-boot:run

# Run tests
./mvnw test

# Run a single test class
./mvnw test -Dtest=StockHelperApplicationTests

# Compile only (fast check)
./mvnw compile

# Package without tests
./mvnw package -DskipTests
```

## Tech Stack

- **Java 17** — source and target version
- **Spring Boot 3.5.14** — spring-boot-starter-web + data-jpa + validation + thymeleaf
- **MySQL 8** — production database (H2 for test profile)
- **Caffeine** — local caching
- **Lombok** — annotation processing; excluded from final JAR
- **Maven 3.9.16** — build tool via Maven Wrapper
- **ECharts + Bootstrap 5 + HTMX** — frontend

## Key Architecture

### 插件式引擎

- **AnalysisPlugin** 接口: `name()`, `dimension()`, `analyze(stockCode, marketData)`, `weight()`
- **DataSourcePlugin** 接口: `name()`, `dataType()`, `fetch(stockCode)`, `schedule(registrar)`
- **PluginRegistry** 自动注册所有 `@Component` 实现类
- **AnalysisEngine** 调用所有插件，加权汇总评分

### 三维度分析

- **FundamentalPlugin** (30%): PE/PB/ROE/增长率/负债率/股息率
- **TechnicalPlugin** (25%): 均线/MACD/RSI
- **NewsFundPlugin** (30%): 北向资金/解禁/大宗交易/新闻情感

### 综合评分

- AnalysisEngine 加权汇总: >75偏多 / 50-75观望 / <50偏空

### LLM 解读

- 支持 Claude API，通过 `application.yml` 配置切换
- Prompt 模板在 `resources/prompts/`
- 调用失败降级到规则引擎结果

### 数据源

- mootdx 行情数据，从 MySQL 读取（定时采集入库）
- 新增数据源只需实现 DataSourcePlugin + @Component

## Project Package Structure

```
com.das.stockhelper
├── config/                  # Spring 配置
├── web/
│   ├── api/                 # REST API controllers (ApiResponse envelope)
│   └── page/                # Thymeleaf page controller
├── analysis/
│   ├── model/               # AnalysisResultVO, MarketData, Signal, SignalType, SignalStrength
│   ├── plugin/              # AnalysisPlugin + DataSourcePlugin interfaces
│   │   └── impl/            # FundamentalPlugin, TechnicalPlugin, NewsFundPlugin
│   ├── engine/              # AnalysisEngine, PluginRegistry
│   └── config/              # AnalysisConfig (auto-register plugins)
├── datasource/
│   ├── plugin/              # MootdxQuoteSource
│   ├── model/               # QuoteData
│   └── config/              # DataSourceConfig (auto-register plugins)
├── llm/
│   ├── client/              # LlmClient interface + ClaudeClient
│   ├── prompt/              # PromptManager (template rendering)
│   └── config/              # LlmConfig
├── entity/                  # JPA entities (7 tables)
├── repository/              # Spring Data JPA repositories
└── service/                 # WatchlistService, StockAnalysisService
```

## Database Tables

MySQL 8 tables: `stock_basic`, `stock_daily`, `stock_financial`, `stock_news`, `stock_fund_flow`, `analysis_result`, `watchlist`

Test profile uses H2 in-memory database (`application-test.yml`).

## Configuration

- `application.yml` — MySQL connection via env vars: `MYSQL_URL`, `MYSQL_USER`, `MYSQL_PASSWORD`
- `application-dev.yml` — dev profile with SQL logging
- LLM config: `llm.provider`, `llm.claude.api-key` (env var: `CLAUDE_API_KEY`)
