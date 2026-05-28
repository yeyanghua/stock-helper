# Stock Helper 炒股助手 — 设计文档

## 概述

Stock Helper 是一个面向小团队/朋友圈的 A 股综合分析助手，通过基本面、技术面、消息面/资金面三个维度独立分析，再由综合评分引擎加权汇总并生成操作建议，LLM 辅助解读新闻、研报和生成综合分析报告。

- **用户**：小团队/朋友圈
- **交互方式**：Web 界面查看
- **数据源**：免费开源接口（mootdx/东财/腾讯等）
- **智能程度**：规则引擎 + LLM 辅助解读

## 架构：单体核心 + 插件式模块

采用 Spring Boot 单体部署，核心引擎和数据源均以插件式接口接入，新增分析维度或数据源只需实现接口 + `@Component`，无需修改核心代码。

```
表现层（Thymeleaf + REST API）
    ↓
核心引擎层
    ├─ 分析引擎（AnalysisPlugin 插件式）
    │   ├─ FundamentalPlugin
    │   ├─ TechnicalPlugin
    │   ├─ NewsFundPlugin
    │   └─ ScorePlugin（汇总）
    ├─ LLM 解读模块
    └─ PluginRegistry（自动发现与注册）
    ↓
数据层
    ├─ DataSourcePlugin 插件式
    │   ├─ MootdxQuoteSource
    │   ├─ EastMoneyFinancialSource
    │   ├─ TencentQuoteSource
    │   └─ 可扩展...
    ├─ 数据采集调度（@Scheduled + 异步）
    ├─ Caffeine 本地缓存
    └─ MySQL 持久化
```

**数据流**：定时采集 → MySQL 存储 → 分析引擎计算 → LLM 解读增强 → 综合评分 → Web/API 展示

## 核心接口设计

### AnalysisPlugin

```java
public interface AnalysisPlugin {
    String name();        // "基本面分析"
    String dimension();   // "FUNDAMENTAL" | "TECHNICAL" | "NEWS_FUND"
    AnalysisResult analyze(String stockCode, MarketData data);
    int weight();         // 评分权重
}
```

**AnalysisResult 结构**：
- `score`（0-100）
- `signals`（List<Signal>，每个含 type/strength/description）
- `summary`（简要结论）
- `details`（Map，详细数据）

每个插件独立计算评分和信号，ScorePlugin 按 weight 加权汇总。

### DataSourcePlugin

```java
public interface DataSourcePlugin {
    String name();        // "mootdx行情"
    String dataType();   // "QUOTE" | "FINANCIAL" | "NEWS" | "FUND_FLOW"
    MarketData fetch(String stockCode);
    void schedule(ScheduledTaskRegistrar registrar);  // 注册定时采集
}
```

**MarketData 结构**：
- `quoteData`（行情数据）
- `financialData`（财务数据）
- `newsData`（新闻/公告）
- `fundFlowData`（资金流向）
- `technicalData`（K线+指标）

分析插件只依赖 MarketData 接口，不依赖具体数据源。

### 插件注册与发现

Spring `@Component` 自动扫描 → `PluginRegistry` 按 dimension/dataType 分组收集 → 分析引擎调用链。

## 四个分析维度

### FundamentalPlugin — 基本面分析（权重 30%）

**分析指标**：PE/PB 估值（行业对比）、ROE 盈利能力、营收/净利润增长率、负债率/现金流、股息率

**评分逻辑**：
- 低 PE/PB（行业低位）→ 加分
- ROE > 15% → 加分
- 营收增长 > 20% → 加分
- 负债率 > 70% → 减分
- 行业排名分位映射评分

**信号示例**：PE 高于行业 80 分位（风险）、ROE 连续3年 > 15%（利好）

### TechnicalPlugin — 技术面分析（权重 25%）

**分析指标**：均线系统（MA5/10/20/60）、MACD（金叉/死叉）、KDJ（超买/超卖）、RSI、布林带（突破/收敛）、成交量配合

**评分逻辑**：
- 多头排列 → 加分
- MACD 金叉 → 加分
- KDJ > 80 → 减分（超买）
- 放量突破布林上轨 → 加分
- 量价背离 → 减分

**信号示例**：MACD 金叉形成（利好）、量价背离注意风险（风险）

### NewsFundPlugin — 消息面/资金面分析（权重 30%）

**分析指标**：新闻情感（LLM解读）、研报评级汇总、北向资金流向、龙虎榜数据、大宗交易、融资融券余额、解禁预告

**评分逻辑**：
- 北向净流入 → 加分
- 研报多数看多 → 加分
- 大宗交易折价 → 减分
- 即将大额解禁 → 减分
- LLM 情感评分映射

**信号示例**：北向连续3日净流入（利好）、7天后有大额解禁（风险）

### ScorePlugin — 综合评分

- 加权平均 = Σ(score × weight) / Σweight
- 信号冲突检测（如基本面好但技术面差）
- 风险提示增强（多维度同时预警时加重提示）
- LLM 综合解读（输入三维度评分+信号，输出通俗分析报告）

**操作建议**：
- >75：偏多
- 50-75：观望
- <50：偏空

## 数据层设计

### 数据采集调度

| 数据类型 | 采集频率 | 说明 |
|---------|---------|------|
| 实时行情 | 盘中每5分钟 | 开盘期间 |
| 日线数据 | 每日收盘后 | 15:30后 |
| 财务数据 | 每季度发布后 | 财报季 |
| 新闻/公告 | 每30分钟 | 盘中 |
| 北向/龙虎榜 | 每日收盘后 | |
| 研报 | 每日一次 | |
| 解禁/大宗 | 每日一次 | |

### 缓存策略

- Caffeine 本地缓存
- 行情数据：5分钟 TTL
- 财务数据：1天 TTL
- 查询时优先缓存，缓存 miss 则实时采集

### 容错

- 单数据源失败不影响整体分析
- 采集异常记录日志，降级到旧数据
- Spring `@Scheduled` + `@Async` 异步执行

### MySQL 存储模型

```sql
-- 股票基础信息
CREATE TABLE stock_basic (
    code VARCHAR(10) PRIMARY KEY,
    name VARCHAR(50) NOT NULL,
    industry VARCHAR(50),
    list_date DATE
);

-- 日线行情
CREATE TABLE stock_daily (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(10) NOT NULL,
    trade_date DATE NOT NULL,
    open DECIMAL(10,2),
    close DECIMAL(10,2),
    high DECIMAL(10,2),
    low DECIMAL(10,2),
    volume BIGINT,
    amount DECIMAL(18,2),
    turnover DECIMAL(10,4),
    UNIQUE KEY uk_code_date (code, trade_date)
);

-- 财务数据
CREATE TABLE stock_financial (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(10) NOT NULL,
    report_date DATE NOT NULL,
    pe DECIMAL(10,2),
    pb DECIMAL(10,2),
    roe DECIMAL(10,4),
    revenue_growth DECIMAL(10,4),
    net_profit_growth DECIMAL(10,4),
    debt_ratio DECIMAL(10,4),
    dividend_yield DECIMAL(10,4),
    UNIQUE KEY uk_code_report (code, report_date)
);

-- 新闻/公告
CREATE TABLE stock_news (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(10) NOT NULL,
    publish_date DATETIME NOT NULL,
    title VARCHAR(500),
    content TEXT,
    source VARCHAR(50),
    sentiment_score DECIMAL(5,2),
    INDEX idx_code_date (code, publish_date)
);

-- 资金流向
CREATE TABLE stock_fund_flow (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(10) NOT NULL,
    trade_date DATE NOT NULL,
    north_flow DECIMAL(18,2),
    dragon_tiger TEXT,
    margin_balance DECIMAL(18,2),
    block_trade TEXT,
    unlock_schedule TEXT,
    UNIQUE KEY uk_code_date (code, trade_date)
);

-- 分析结果
CREATE TABLE analysis_result (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(10) NOT NULL,
    analysis_date DATE NOT NULL,
    total_score INT,
    operation_advice VARCHAR(20),
    fundamental_score INT,
    technical_score INT,
    news_fund_score INT,
    signals_json JSON,
    llm_report TEXT,
    UNIQUE KEY uk_code_date (code, analysis_date)
);

-- 自选股
CREATE TABLE watchlist (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(10) NOT NULL,
    added_date DATE NOT NULL,
    group_name VARCHAR(50) DEFAULT 'default',
    UNIQUE KEY uk_code_group (code, group_name)
);
```

## LLM 解读模块

### 三个调用场景

1. **新闻情感解读**：输入新闻标题+摘要 → 输出情感倾向（正面/中性/负面）+ 影响评级（高/中/低）
2. **研报要点提取**：输入研报内容 → 输出核心观点 + 目标价
3. **综合分析报告**：输入三维度评分+信号 → 输出通俗分析报告

### 配置

- 支持 OpenAI / Claude / 本地模型，通过 `application.yml` 切换
- 默认使用 Claude API
- Prompt 模板化，存放在 `resources/prompts/` 目录，可调优
- 调用结果缓存（相同输入不重复调用）
- 调用失败降级：规则引擎结果直接作为 summary

## Web 展现层

### 页面结构

1. **自选股列表页 /** — 搜索添加股票，一览评分和涨跌，点击跳转分析页
2. **个股分析页 /stock/{code}** — 综合评分 + 评分雷达图 + K线图(MACD/KDJ) + 三维度详情 + AI综合报告

### REST API

```
# 自选股
GET    /api/watchlist
POST   /api/watchlist          { code }
DELETE /api/watchlist/{code}

# 分析
GET    /api/stock/{code}/analysis       全维度分析
GET    /api/stock/{code}/score          综合评分
GET    /api/stock/{code}/fundamental     基本面详情
GET    /api/stock/{code}/technical       技术面详情
GET    /api/stock/{code}/news-fund       消息/资金面详情

# 数据
GET    /api/stock/{code}/quote           实时行情
GET    /api/stock/{code}/daily?period=30 日线数据
GET    /api/stock/{code}/financial        财务数据

# 搜索
GET    /api/stock/search?keyword=茅台
```

### 统一响应格式

```json
{
  "success": true,
  "data": { ... },
  "error": null,
  "timestamp": "2026-05-28T10:00:00"
}
```

### 前端技术

- Thymeleaf 服务端渲染
- ECharts 图表（K线图 + 评分雷达图）
- Bootstrap 5 响应式布局
- HTMX 局部刷新（无需整页重载）
- 少量 vanilla JS 交互

## 项目包结构

```
com.das.stockhelper
├── config/                  # Spring 配置类
├── web/                     # Controller 层
│   ├── api/                 # REST API
│   └── page/                # Thymeleaf 页面
├── analysis/                # 分析引擎
│   ├── plugin/              # AnalysisPlugin 接口 + 各维度实现
│   ├── model/               # AnalysisResult, Signal 等
│   └── engine/              # AnalysisEngine, PluginRegistry
├── datasource/              # 数据源
│   ├── plugin/              # DataSourcePlugin 接口 + 各数据源实现
│   ├── model/               # MarketData 及子结构
│   └── scheduler/           # 采集调度
├── llm/                     # LLM 解读模块
│   ├── client/              # LLM API 客户端
│   └── prompt/              # Prompt 模板管理
├── repository/               # JPA Repository
├── entity/                  # JPA Entity
└── service/                 # 业务 Service（自选股等）
```

## 技术栈

| 项 | 选型 |
|----|------|
| 语言 | Java 17 |
| 框架 | Spring Boot 3.5.14 |
| 模板 | Thymeleaf |
| 图表 | ECharts |
| 样式 | Bootstrap 5 |
| 交互 | HTMX |
| ORM | Spring Data JPA + Hibernate |
| 数据库 | MySQL 8 |
| 缓存 | Caffeine |
| 构建 | Maven 3.9 + Wrapper |
| 代码简化 | Lombok |
| LLM | Claude API（可切换） |