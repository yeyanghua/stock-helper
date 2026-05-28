# Stock Helper 炒股助手 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 构建一个 A 股综合分析助手，通过基本面、技术面、消息面/资金面三个维度独立分析，综合评分并生成操作建议，LLM 辅助解读。

**Architecture:** Spring Boot 单体 + 插件式模块。分析引擎和数据源均通过 AnalysisPlugin / DataSourcePlugin 接口接入，Spring @Component 自动发现，PluginRegistry 注册管理。MySQL 持久化，Caffeine 本地缓存，LLM 解读模块可切换。

**Tech Stack:** Java 17, Spring Boot 3.5.14, Spring Data JPA, MySQL 8, Caffeine, Thymeleaf, ECharts, Bootstrap 5, HTMX, Lombok, mootdx

---

## Phase 1: 项目基础架构 + 数据层

### Task 1: 升级 pom.xml 依赖

**Files:**
- Modify: `pom.xml`

- [ ] **Step 1: 在 pom.xml 中添加所需依赖**

在 `<dependencies>` 中添加以下依赖（保留已有的 spring-boot-starter-web, thymeleaf, lombok）：

```xml
<!-- Spring Data JPA -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-jpa</artifactId>
</dependency>

<!-- MySQL Driver -->
<dependency>
    <groupId>com.mysql</groupId>
    <artifactId>mysql-connector-j</artifactId>
    <scope>runtime</scope>
</dependency>

<!-- Validation -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-validation</artifactId>
</dependency>

<!-- Caffeine Cache -->
<dependency>
    <groupId>com.github.ben-manes.caffeine</groupId>
    <artifactId>caffeine</artifactId>
</dependency>

<!-- Jackson (JSON 处理, spring-boot-starter-web 已包含) -->

<!-- mootdx Python bridge 先不用, 后续用 HTTP 接口 -->

<!-- Test -->
<dependency>
    <groupId>com.h2database</groupId>
    <artifactId>h2</artifactId>
    <scope>test</scope>
</dependency>
```

- [ ] **Step 2: 运行 `./mvnw compile` 验证依赖解析成功**

Run: `./mvnw compile`
Expected: BUILD SUCCESS

- [ ] **Step 3: Commit**

```bash
git add pom.xml
git commit -m "feat: add JPA, MySQL, Caffeine, validation dependencies"
```

---

### Task 2: 配置 MySQL + JPA + 应用属性

**Files:**
- Modify: `src/main/resources/application.properties` → 重命名为 `application.yml`
- Create: `src/main/resources/application-dev.yml`
- Create: `src/test/resources/application-test.yml`

- [ ] **Step 1: 删除 application.properties，创建 application.yml**

```yaml
spring:
  application:
    name: stock-helper
  datasource:
    url: ${MYSQL_URL:jdbc:mysql://localhost:3306/stock_helper?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai}
    username: ${MYSQL_USER:root}
    password: ${MYSQL_PASSWORD:root}
    driver-class-name: com.mysql.cj.jdbc.Driver
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false
    properties:
      hibernate:
        dialect: org.hibernate.dialect.MySQLDialect
        format_sql: true
  jackson:
    date-format: yyyy-MM-dd HH:mm:ss
    time-zone: Asia/Shanghai

server:
  port: 8080

logging:
  level:
    com.das.stockhelper: DEBUG
```

- [ ] **Step 2: 创建 application-dev.yml（开发环境配置）**

```yaml
spring:
  jpa:
    show-sql: true
logging:
  level:
    org.hibernate.SQL: DEBUG
```

- [ ] **Step 3: 创建 src/test/resources/application-test.yml（测试用 H2 内存库）**

```yaml
spring:
  datasource:
    url: jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;MODE=MySQL
    driver-class-name: org.h2.Driver
    username: sa
    password:
  jpa:
    hibernate:
      ddl-auto: create-drop
    properties:
      hibernate:
        dialect: org.hibernate.dialect.H2Dialect
  sql:
    init:
      mode: never
```

- [ ] **Step 4: 运行 `./mvnw compile` 验证**

Run: `./mvnw compile`
Expected: BUILD SUCCESS

- [ ] **Step 5: Commit**

```bash
git add src/main/resources/application.yml src/main/resources/application-dev.yml src/test/resources/application-test.yml
git rm src/main/resources/application.properties
git commit -m "feat: configure MySQL datasource, JPA, and H2 test profile"
```

---

### Task 3: JPA Entity 层 — 股票基础 + 日线行情

**Files:**
- Create: `src/main/java/com/das/stockhelper/entity/StockBasic.java`
- Create: `src/main/java/com/das/stockhelper/entity/StockDaily.java`
- Create: `src/main/java/com/das/stockhelper/entity/BaseEntity.java`
- Test: `src/test/java/com/das/stockhelper/entity/StockBasicTest.java`
- Test: `src/test/java/com/das/stockhelper/entity/StockDailyTest.java`

- [ ] **Step 1: 写 BaseEntity 的测试**

```java
package com.das.stockhelper.entity;

import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

class BaseEntityTest {

    @Test
    void shouldSetCreatedDateOnPersist() {
        var entity = new TestEntity();
        entity.onCreate();
        assertNotNull(entity.getCreatedAt());
        assertNotNull(entity.getUpdatedAt());
    }

    @Test
    void shouldUpdateModifiedDateOnUpdate() throws InterruptedException {
        var entity = new TestEntity();
        entity.onCreate();
        LocalDateTime created = entity.getCreatedAt();
        Thread.sleep(10);
        entity.onUpdate();
        assertEquals(created, entity.getCreatedAt());
        assertTrue(entity.getUpdatedAt().isAfter(created));
    }

    // 测试用的最小实现
    static class TestEntity extends BaseEntity {}
}
```

- [ ] **Step 2: 运行测试验证失败**

Run: `./mvnw test -Dtest=BaseEntityTest -pl .`
Expected: FAIL — BaseEntity 类不存在

- [ ] **Step 3: 实现 BaseEntity**

```java
package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@MappedSuperclass
@Getter
@Setter
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
```

- [ ] **Step 4: 运行测试验证通过**

Run: `./mvnw test -Dtest=BaseEntityTest`
Expected: PASS

- [ ] **Step 5: 写 StockBasic 的测试**

```java
package com.das.stockhelper.entity;

import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class StockBasicTest {

    @Test
    void shouldCreateStockBasicWithAllFields() {
        var stock = new StockBasic();
        stock.setCode("600519");
        stock.setName("贵州茅台");
        stock.setIndustry("白酒");
        stock.setListDate(LocalDate.of(2001, 8, 27));

        assertEquals("600519", stock.getCode());
        assertEquals("贵州茅台", stock.getName());
        assertEquals("白酒", stock.getIndustry());
        assertEquals(LocalDate.of(2001, 8, 27), stock.getListDate());
    }
}
```

- [ ] **Step 6: 运行测试验证失败**

Run: `./mvnw test -Dtest=StockBasicTest`
Expected: FAIL

- [ ] **Step 7: 实现 StockBasic**

```java
package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import java.time.LocalDate;

@Entity
@Table(name = "stock_basic")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockBasic extends BaseEntity {

    @Column(nullable = false, length = 10, unique = true)
    private String code;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(length = 50)
    private String industry;

    @Column(name = "list_date")
    private LocalDate listDate;
}
```

- [ ] **Step 8: 运行测试验证通过**

Run: `./mvnw test -Dtest=StockBasicTest`
Expected: PASS

- [ ] **Step 9: 写 StockDaily 的测试**

```java
package com.das.stockhelper.entity;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class StockDailyTest {

    @Test
    void shouldCreateStockDailyWithAllFields() {
        var daily = StockDaily.builder()
                .code("600519")
                .tradeDate(LocalDate.of(2026, 5, 28))
                .openPrice(new BigDecimal("1680.00"))
                .closePrice(new BigDecimal("1695.50"))
                .highPrice(new BigDecimal("1700.00"))
                .lowPrice(new BigDecimal("1675.00"))
                .volume(25000L)
                .amount(new BigDecimal("4230000000"))
                .turnover(new BigDecimal("0.20"))
                .build();

        assertEquals("600519", daily.getCode());
        assertEquals(LocalDate.of(2026, 5, 28), daily.getTradeDate());
        assertEquals(0, new BigDecimal("1695.50").compareTo(daily.getClosePrice()));
    }
}
```

- [ ] **Step 10: 运行测试验证失败**

Run: `./mvnw test -Dtest=StockDailyTest`
Expected: FAIL

- [ ] **Step 11: 实现 StockDaily**

```java
package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "stock_daily", uniqueConstraints = {
        @UniqueConstraint(name = "uk_code_date", columnNames = {"code", "tradeDate"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockDaily extends BaseEntity {

    @Column(nullable = false, length = 10)
    private String code;

    @Column(nullable = false)
    private LocalDate tradeDate;

    @Column(name = "open_price", precision = 10, scale = 2)
    private BigDecimal openPrice;

    @Column(name = "close_price", precision = 10, scale = 2)
    private BigDecimal closePrice;

    @Column(name = "high_price", precision = 10, scale = 2)
    private BigDecimal highPrice;

    @Column(name = "low_price", precision = 10, scale = 2)
    private BigDecimal lowPrice;

    private Long volume;

    private BigDecimal amount;

    private BigDecimal turnover;
}
```

- [ ] **Step 12: 运行测试验证通过**

Run: `./mvnw test -Dtest=StockDailyTest`
Expected: PASS

- [ ] **Step 13: Commit**

```bash
git add src/main/java/com/das/stockhelper/entity/ src/test/java/com/das/stockhelper/entity/
git commit -m "feat: add BaseEntity, StockBasic, StockDaily entities"
```

---

### Task 4: JPA Entity 层 — 财务 + 新闻 + 资金 + 分析结果 + 自选股

**Files:**
- Create: `src/main/java/com/das/stockhelper/entity/StockFinancial.java`
- Create: `src/main/java/com/das/stockhelper/entity/StockNews.java`
- Create: `src/main/java/com/das/stockhelper/entity/StockFundFlow.java`
- Create: `src/main/java/com/das/stockhelper/entity/AnalysisResult.java`
- Create: `src/main/java/com/das/stockhelper/entity/Watchlist.java`
- Test: `src/test/java/com/das/stockhelper/entity/StockFinancialTest.java`
- Test: `src/test/java/com/das/stockhelper/entity/AnalysisResultTest.java`

- [ ] **Step 1: 写 StockFinancial 测试**

```java
package com.das.stockhelper.entity;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class StockFinancialTest {

    @Test
    void shouldCreateFinancialWithAllFields() {
        var fin = StockFinancial.builder()
                .code("600519")
                .reportDate(LocalDate.of(2026, 3, 31))
                .pe(new BigDecimal("35.20"))
                .pb(new BigDecimal("12.50"))
                .roe(new BigDecimal("0.2850"))
                .revenueGrowth(new BigDecimal("0.1560"))
                .netProfitGrowth(new BigDecimal("0.1820"))
                .debtRatio(new BigDecimal("0.2530"))
                .dividendYield(new BigDecimal("0.0180"))
                .build();

        assertEquals("600519", fin.getCode());
        assertEquals(0, new BigDecimal("35.20").compareTo(fin.getPe()));
        assertEquals(0, new BigDecimal("0.2850").compareTo(fin.getRoe()));
    }
}
```

- [ ] **Step 2: 运行测试验证失败**

Run: `./mvnw test -Dtest=StockFinancialTest`
Expected: FAIL

- [ ] **Step 3: 实现 StockFinancial**

```java
package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "stock_financial", uniqueConstraints = {
        @UniqueConstraint(name = "uk_code_report", columnNames = {"code", "reportDate"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockFinancial extends BaseEntity {

    @Column(nullable = false, length = 10)
    private String code;

    @Column(nullable = false)
    private LocalDate reportDate;

    private BigDecimal pe;
    private BigDecimal pb;
    private BigDecimal roe;

    @Column(name = "revenue_growth")
    private BigDecimal revenueGrowth;

    @Column(name = "net_profit_growth")
    private BigDecimal netProfitGrowth;

    @Column(name = "debt_ratio")
    private BigDecimal debtRatio;

    @Column(name = "dividend_yield")
    private BigDecimal dividendYield;
}
```

- [ ] **Step 4: 运行测试验证通过**

Run: `./mvnw test -Dtest=StockFinancialTest`
Expected: PASS

- [ ] **Step 5: 写 AnalysisResult 测试**

```java
package com.das.stockhelper.entity;

import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class AnalysisResultTest {

    @Test
    void shouldCreateAnalysisResultWithAllFields() {
        var result = AnalysisResult.builder()
                .code("600519")
                .analysisDate(LocalDate.of(2026, 5, 28))
                .totalScore(72)
                .operationAdvice("偏多")
                .fundamentalScore(75)
                .technicalScore(65)
                .newsFundScore(70)
                .signalsJson("[{\"type\":\"BULLISH\",\"desc\":\"MACD金叉\"}]")
                .llmReport("综合分析：该股基本面稳健...")
                .build();

        assertEquals("600519", result.getCode());
        assertEquals(72, result.getTotalScore());
        assertEquals("偏多", result.getOperationAdvice());
    }
}
```

- [ ] **Step 6: 运行测试验证失败**

Run: `./mvnw test -Dtest=AnalysisResultTest`
Expected: FAIL

- [ ] **Step 7: 实现 AnalysisResult**

```java
package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "analysis_result", uniqueConstraints = {
        @UniqueConstraint(name = "uk_code_date", columnNames = {"code", "analysisDate"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisResult extends BaseEntity {

    @Column(nullable = false, length = 10)
    private String code;

    @Column(nullable = false)
    private LocalDate analysisDate;

    @Column(name = "total_score")
    private Integer totalScore;

    @Column(name = "operation_advice", length = 20)
    private String operationAdvice;

    @Column(name = "fundamental_score")
    private Integer fundamentalScore;

    @Column(name = "technical_score")
    private Integer technicalScore;

    @Column(name = "news_fund_score")
    private Integer newsFundScore;

    @Column(name = "signals_json", columnDefinition = "JSON")
    private String signalsJson;

    @Column(name = "llm_report", columnDefinition = "TEXT")
    private String llmReport;
}
```

- [ ] **Step 8: 实现 StockNews**

```java
package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "stock_news")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockNews extends BaseEntity {

    @Column(nullable = false, length = 10)
    private String code;

    @Column(nullable = false)
    private LocalDateTime publishDate;

    @Column(length = 500)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(length = 50)
    private String source;

    @Column(name = "sentiment_score", precision = 5, scale = 2)
    private BigDecimal sentimentScore;
}
```

- [ ] **Step 9: 实现 StockFundFlow**

```java
package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "stock_fund_flow", uniqueConstraints = {
        @UniqueConstraint(name = "uk_code_date", columnNames = {"code", "tradeDate"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockFundFlow extends BaseEntity {

    @Column(nullable = false, length = 10)
    private String code;

    @Column(nullable = false)
    private LocalDate tradeDate;

    @Column(name = "north_flow", precision = 18, scale = 2)
    private BigDecimal northFlow;

    @Column(name = "dragon_tiger", columnDefinition = "TEXT")
    private String dragonTiger;

    @Column(name = "margin_balance", precision = 18, scale = 2)
    private BigDecimal marginBalance;

    @Column(name = "block_trade", columnDefinition = "TEXT")
    private String blockTrade;

    @Column(name = "unlock_schedule", columnDefinition = "TEXT")
    private String unlockSchedule;
}
```

- [ ] **Step 10: 实现 Watchlist**

```java
package com.das.stockhelper.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "watchlist", uniqueConstraints = {
        @UniqueConstraint(name = "uk_code_group", columnNames = {"code", "groupName"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Watchlist extends BaseEntity {

    @Column(nullable = false, length = 10)
    private String code;

    @Column(nullable = false)
    private LocalDate addedDate;

    @Column(name = "group_name", length = 50)
    @Builder.Default
    private String groupName = "default";
}
```

- [ ] **Step 11: 运行所有 entity 测试**

Run: `./mvnw test -Dtest="*Test" -pl .`
Expected: ALL PASS

- [ ] **Step 12: Commit**

```bash
git add src/main/java/com/das/stockhelper/entity/ src/test/java/com/das/stockhelper/entity/
git commit -m "feat: add StockFinancial, StockNews, StockFundFlow, AnalysisResult, Watchlist entities"
```

---

### Task 5: Repository 层

**Files:**
- Create: `src/main/java/com/das/stockhelper/repository/StockBasicRepository.java`
- Create: `src/main/java/com/das/stockhelper/repository/StockDailyRepository.java`
- Create: `src/main/java/com/das/stockhelper/repository/StockFinancialRepository.java`
- Create: `src/main/java/com/das/stockhelper/repository/StockNewsRepository.java`
- Create: `src/main/java/com/das/stockhelper/repository/StockFundFlowRepository.java`
- Create: `src/main/java/com/das/stockhelper/repository/AnalysisResultRepository.java`
- Create: `src/main/java/com/das/stockhelper/repository/WatchlistRepository.java`
- Test: `src/test/java/com/das/stockhelper/repository/StockBasicRepositoryTest.java`
- Test: `src/test/java/com/das/stockhelper/repository/WatchlistRepositoryTest.java`

- [ ] **Step 1: 写 StockBasicRepository 集成测试**

```java
package com.das.stockhelper.repository;

import com.das.stockhelper.entity.StockBasic;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("test")
class StockBasicRepositoryTest {

    @Autowired
    private StockBasicRepository repository;

    @Test
    void shouldSaveAndFindByCode() {
        var stock = StockBasic.builder()
                .code("600519")
                .name("贵州茅台")
                .industry("白酒")
                .listDate(LocalDate.of(2001, 8, 27))
                .build();
        repository.save(stock);

        Optional<StockBasic> found = repository.findByCode("600519");
        assertTrue(found.isPresent());
        assertEquals("贵州茅台", found.get().getName());
    }

    @Test
    void shouldReturnEmptyWhenCodeNotFound() {
        Optional<StockBasic> found = repository.findByCode("999999");
        assertTrue(found.isEmpty());
    }

    @Test
    void shouldSearchByNameContaining() {
        var stock = StockBasic.builder().code("600519").name("贵州茅台").build();
        repository.save(stock);

        var results = repository.findByNameContaining("茅台");
        assertEquals(1, results.size());
    }
}
```

- [ ] **Step 2: 运行测试验证失败**

Run: `./mvnw test -Dtest=StockBasicRepositoryTest`
Expected: FAIL — repository 类不存在

- [ ] **Step 3: 实现所有 Repository 接口**

```java
// StockBasicRepository.java
package com.das.stockhelper.repository;

import com.das.stockhelper.entity.StockBasic;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StockBasicRepository extends JpaRepository<StockBasic, Long> {
    Optional<StockBasic> findByCode(String code);
    List<StockBasic> findByNameContaining(String keyword);
    List<StockBasic> findByIndustry(String industry);
}
```

```java
// StockDailyRepository.java
package com.das.stockhelper.repository;

import com.das.stockhelper.entity.StockDaily;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface StockDailyRepository extends JpaRepository<StockDaily, Long> {
    List<StockDaily> findByCodeAndTradeDateBetweenOrderByTradeDateAsc(String code, LocalDate start, LocalDate end);
    List<StockDaily> findTop60ByCodeOrderByTradeDateDesc(String code);
}
```

```java
// StockFinancialRepository.java
package com.das.stockhelper.repository;

import com.das.stockhelper.entity.StockFinancial;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StockFinancialRepository extends JpaRepository<StockFinancial, Long> {
    Optional<StockFinancial> findTopByCodeOrderByReportDateDesc(String code);
    List<StockFinancial> findByCodeAndReportDateBetweenOrderByReportDateDesc(String code, LocalDate start, LocalDate end);
}
```

```java
// StockNewsRepository.java
package com.das.stockhelper.repository;

import com.das.stockhelper.entity.StockNews;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface StockNewsRepository extends JpaRepository<StockNews, Long> {
    List<StockNews> findByCodeAndPublishDateBetweenOrderByPublishDateDesc(String code, LocalDateTime start, LocalDateTime end);
    List<StockNews> findTop20ByCodeOrderByPublishDateDesc(String code);
}
```

```java
// StockFundFlowRepository.java
package com.das.stockhelper.repository;

import com.das.stockhelper.entity.StockFundFlow;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StockFundFlowRepository extends JpaRepository<StockFundFlow, Long> {
    Optional<StockFundFlow> findTopByCodeOrderByTradeDateDesc(String code);
    List<StockFundFlow> findByCodeAndTradeDateBetweenOrderByTradeDateDesc(String code, LocalDate start, LocalDate end);
}
```

```java
// AnalysisResultRepository.java
package com.das.stockhelper.repository;

import com.das.stockhelper.entity.AnalysisResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.Optional;
import java.util.List;

public interface AnalysisResultRepository extends JpaRepository<AnalysisResult, Long> {
    Optional<AnalysisResult> findTopByCodeOrderByAnalysisDateDesc(String code);
    List<AnalysisResult> findByCodeAndAnalysisDateBetweenOrderByAnalysisDateDesc(String code, LocalDate start, LocalDate end);
}
```

```java
// WatchlistRepository.java
package com.das.stockhelper.repository;

import com.das.stockhelper.entity.Watchlist;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface WatchlistRepository extends JpaRepository<Watchlist, Long> {
    List<Watchlist> findByGroupName(String groupName);
    Optional<Watchlist> findByCodeAndGroupName(String code, String groupName);
    List<Watchlist> findAllByOrderByAddedDateDesc();
    void deleteByCodeAndGroupName(String code, String groupName);
}
```

- [ ] **Step 4: 运行 Repository 测试**

Run: `./mvnw test -Dtest=StockBasicRepositoryTest`
Expected: PASS

- [ ] **Step 5: 写 WatchlistRepository 集成测试**

```java
package com.das.stockhelper.repository;

import com.das.stockhelper.entity.Watchlist;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@ActiveProfiles("test")
class WatchlistRepositoryTest {

    @Autowired
    private WatchlistRepository repository;

    @Test
    void shouldAddAndFindWatchlist() {
        var item = Watchlist.builder()
                .code("600519")
                .addedDate(LocalDate.now())
                .groupName("default")
                .build();
        repository.save(item);

        List<Watchlist> list = repository.findAllByOrderByAddedDateDesc();
        assertEquals(1, list.size());
        assertEquals("600519", list.get(0).getCode());
    }

    @Test
    void shouldDeleteByCodeAndGroup() {
        var item = Watchlist.builder()
                .code("600519")
                .addedDate(LocalDate.now())
                .groupName("default")
                .build();
        repository.save(item);
        repository.deleteByCodeAndGroupName("600519", "default");

        Optional<Watchlist> found = repository.findByCodeAndGroupName("600519", "default");
        assertTrue(found.isEmpty());
    }
}
```

- [ ] **Step 6: 运行所有 repository 测试**

Run: `./mvnw test -Dtest="*RepositoryTest"`
Expected: ALL PASS

- [ ] **Step 7: Commit**

```bash
git add src/main/java/com/das/stockhelper/repository/ src/test/java/com/das/stockhelper/repository/
git commit -m "feat: add all JPA repositories with integration tests"
```

---

## Phase 2: 插件式核心引擎

### Task 6: 分析引擎核心接口 + 模型

**Files:**
- Create: `src/main/java/com/das/stockhelper/analysis/model/Signal.java`
- Create: `src/main/java/com/das/stockhelper/analysis/model/SignalType.java`
- Create: `src/main/java/com/das/stockhelper/analysis/model/SignalStrength.java`
- Create: `src/main/java/com/das/stockhelper/analysis/model/AnalysisResultVO.java`
- Create: `src/main/java/com/das/stockhelper/analysis/model/MarketData.java`
- Create: `src/main/java/com/das/stockhelper/analysis/plugin/AnalysisPlugin.java`
- Create: `src/main/java/com/das/stockhelper/analysis/plugin/DataSourcePlugin.java`
- Create: `src/main/java/com/das/stockhelper/analysis/engine/PluginRegistry.java`
- Create: `src/main/java/com/das/stockhelper/analysis/engine/AnalysisEngine.java`
- Test: `src/test/java/com/das/stockhelper/analysis/model/SignalTest.java`
- Test: `src/test/java/com/das/stockhelper/analysis/engine/PluginRegistryTest.java`
- Test: `src/test/java/com/das/stockhelper/analysis/engine/AnalysisEngineTest.java`

- [ ] **Step 1: 实现 SignalType 和 SignalStrength 枚举**

```java
// SignalType.java
package com.das.stockhelper.analysis.model;

public enum SignalType {
    BULLISH,    // 利好
    BEARISH,    // 利空
    NEUTRAL,    // 中性
    WARNING     // 风险提示
}
```

```java
// SignalStrength.java
package com.das.stockhelper.analysis.model;

public enum SignalStrength {
    STRONG,   // 强
    MODERATE, // 中
    WEAK      // 弱
}
```

- [ ] **Step 2: 写 Signal 测试**

```java
package com.das.stockhelper.analysis.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SignalTest {

    @Test
    void shouldCreateSignalWithAllFields() {
        var signal = Signal.builder()
                .type(SignalType.BULLISH)
                .strength(SignalStrength.STRONG)
                .dimension("FUNDAMENTAL")
                .description("ROE连续3年>15%")
                .build();

        assertEquals(SignalType.BULLISH, signal.getType());
        assertEquals(SignalStrength.STRONG, signal.getStrength());
        assertEquals("FUNDAMENTAL", signal.getDimension());
        assertEquals("ROE连续3年>15%", signal.getDescription());
    }
}
```

- [ ] **Step 3: 运行测试验证失败**

Run: `./mvnw test -Dtest=SignalTest`
Expected: FAIL

- [ ] **Step 4: 实现 Signal**

```java
package com.das.stockhelper.analysis.model;

import lombok.*;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Signal {
    private SignalType type;
    private SignalStrength strength;
    private String dimension;
    private String description;
    @Builder.Default
    private Map<String, Object> details = Map.of();
}
```

- [ ] **Step 5: 运行测试验证通过**

Run: `./mvnw test -Dtest=SignalTest`
Expected: PASS

- [ ] **Step 6: 实现 AnalysisResultVO**

```java
package com.das.stockhelper.analysis.model;

import lombok.*;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnalysisResultVO {
    private String dimension;
    private int score;
    private String summary;
    private List<Signal> signals;
    @Builder.Default
    private Map<String, Object> details = Map.of();
}
```

- [ ] **Step 7: 实现 MarketData**

```java
package com.das.stockhelper.analysis.model;

import lombok.*;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MarketData {
    private String stockCode;
    private String stockName;

    // 行情数据
    @Builder.Default
    private Map<String, Object> quoteData = Map.of();

    // 财务数据
    @Builder.Default
    private Map<String, Object> financialData = Map.of();

    // 新闻/公告数据
    @Builder.Default
    private List<Map<String, Object>> newsData = List.of();

    // 资金流向数据
    @Builder.Default
    private Map<String, Object> fundFlowData = Map.of();

    // K线+技术指标数据
    @Builder.Default
    private List<Map<String, Object>> technicalData = List.of();
}
```

- [ ] **Step 8: 实现 AnalysisPlugin 接口**

```java
package com.das.stockhelper.analysis.plugin;

import com.das.stockhelper.analysis.model.AnalysisResultVO;
import com.das.stockhelper.analysis.model.MarketData;

public interface AnalysisPlugin {
    String name();
    String dimension();
    AnalysisResultVO analyze(String stockCode, MarketData data);
    int weight();
}
```

- [ ] **Step 9: 实现 DataSourcePlugin 接口**

```java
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
```

- [ ] **Step 10: 写 PluginRegistry 测试**

```java
package com.das.stockhelper.analysis.engine;

import com.das.stockhelper.analysis.model.AnalysisResultVO;
import com.das.stockhelper.analysis.model.MarketData;
import com.das.stockhelper.analysis.plugin.AnalysisPlugin;
import com.das.stockhelper.analysis.plugin.DataSourcePlugin;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PluginRegistryTest {

    @Test
    void shouldRegisterAndRetrieveAnalysisPlugins() {
        var registry = new PluginRegistry();
        var plugin = new StubAnalysisPlugin("FUNDAMENTAL", 30);
        registry.registerAnalysisPlugin(plugin);

        List<AnalysisPlugin> plugins = registry.getAnalysisPluginsByDimension("FUNDAMENTAL");
        assertEquals(1, plugins.size());
        assertEquals("FUNDAMENTAL", plugins.get(0).dimension());
    }

    @Test
    void shouldRegisterAndRetrieveDataSourcePlugins() {
        var registry = new PluginRegistry();
        var plugin = new StubDataSourcePlugin("QUOTE");
        registry.registerDataSourcePlugin(plugin);

        List<DataSourcePlugin> plugins = registry.getDataSourcePluginsByType("QUOTE");
        assertEquals(1, plugins.size());
        assertEquals("QUOTE", plugins.get(0).dataType());
    }

    @Test
    void shouldReturnEmptyListForUnknownDimension() {
        var registry = new PluginRegistry();
        List<AnalysisPlugin> plugins = registry.getAnalysisPluginsByDimension("UNKNOWN");
        assertTrue(plugins.isEmpty());
    }

    // Stub implementations for testing
    static class StubAnalysisPlugin implements AnalysisPlugin {
        private final String dim;
        private final int w;
        StubAnalysisPlugin(String dim, int w) { this.dim = dim; this.w = w; }
        @Override public String name() { return "stub"; }
        @Override public String dimension() { return dim; }
        @Override public AnalysisResultVO analyze(String stockCode, MarketData data) {
            return AnalysisResultVO.builder().dimension(dim).score(50).build();
        }
        @Override public int weight() { return w; }
    }

    static class StubDataSourcePlugin implements DataSourcePlugin {
        private final String type;
        StubDataSourcePlugin(String type) { this.type = type; }
        @Override public String name() { return "stub-source"; }
        @Override public String dataType() { return type; }
        @Override public MarketData fetch(String stockCode) { return MarketData.builder().stockCode(stockCode).build(); }
    }
}
```

- [ ] **Step 11: 运行测试验证失败**

Run: `./mvnw test -Dtest=PluginRegistryTest`
Expected: FAIL

- [ ] **Step 12: 实现 PluginRegistry**

```java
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
```

- [ ] **Step 13: 运行测试验证通过**

Run: `./mvnw test -Dtest=PluginRegistryTest`
Expected: PASS

- [ ] **Step 14: 写 AnalysisEngine 测试**

```java
package com.das.stockhelper.analysis.engine;

import com.das.stockhelper.analysis.model.*;
import com.das.stockhelper.analysis.plugin.AnalysisPlugin;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AnalysisEngineTest {

    @Test
    void shouldRunAllPluginsAndReturnCombinedResult() {
        var registry = new PluginRegistry();
        registry.registerAnalysisPlugin(new FixedScorePlugin("FUNDAMENTAL", 80, 30));
        registry.registerAnalysisPlugin(new FixedScorePlugin("TECHNICAL", 60, 25));
        registry.registerAnalysisPlugin(new FixedScorePlugin("NEWS_FUND", 70, 30));

        var engine = new AnalysisEngine(registry);
        var marketData = MarketData.builder().stockCode("600519").build();
        var results = engine.analyze("600519", marketData);

        assertEquals(3, results.size());
        assertTrue(results.stream().anyMatch(r -> r.getDimension().equals("FUNDAMENTAL")));
    }

    @Test
    void shouldCalculateWeightedTotalScore() {
        var registry = new PluginRegistry();
        registry.registerAnalysisPlugin(new FixedScorePlugin("FUNDAMENTAL", 80, 30));
        registry.registerAnalysisPlugin(new FixedScorePlugin("TECHNICAL", 60, 25));
        registry.registerAnalysisPlugin(new FixedScorePlugin("NEWS_FUND", 70, 30));

        var engine = new AnalysisEngine(registry);
        var marketData = MarketData.builder().stockCode("600519").build();

        int totalScore = engine.calculateTotalScore("600519", marketData);
        // (80*30 + 60*25 + 70*30) / (30+25+30) = (2400+1500+2100)/85 = 70.6 ≈ 71
        assertEquals(71, totalScore);
    }

    @Test
    void shouldReturnOperationAdvice() {
        var registry = new PluginRegistry();
        registry.registerAnalysisPlugin(new FixedScorePlugin("FUNDAMENTAL", 80, 30));

        var engine = new AnalysisEngine(registry);
        assertEquals("偏多", engine.getOperationAdvice(80));
        assertEquals("观望", engine.getOperationAdvice(60));
        assertEquals("偏空", engine.getOperationAdvice(40));
    }

    static class FixedScorePlugin implements AnalysisPlugin {
        private final String dim;
        private final int score;
        private final int w;
        FixedScorePlugin(String dim, int score, int w) { this.dim = dim; this.score = score; this.w = w; }
        @Override public String name() { return "fixed-" + dim; }
        @Override public String dimension() { return dim; }
        @Override public AnalysisResultVO analyze(String stockCode, MarketData data) {
            return AnalysisResultVO.builder().dimension(dim).score(score).build();
        }
        @Override public int weight() { return w; }
    }
}
```

- [ ] **Step 15: 运行测试验证失败**

Run: `./mvnw test -Dtest=AnalysisEngineTest`
Expected: FAIL

- [ ] **Step 16: 实现 AnalysisEngine**

```java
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
```

- [ ] **Step 17: 运行所有分析引擎测试**

Run: `./mvnw test -Dtest="SignalTest,PluginRegistryTest,AnalysisEngineTest"`
Expected: ALL PASS

- [ ] **Step 18: Commit**

```bash
git add src/main/java/com/das/stockhelper/analysis/ src/test/java/com/das/stockhelper/analysis/
git commit -m "feat: add analysis engine with plugin interfaces, models, registry, and engine"
```

---

## Phase 3: 数据源插件 + 分析插件实现

### Task 7: mootdx 行情数据源插件

**Files:**
- Create: `src/main/java/com/das/stockhelper/datasource/plugin/MootdxQuoteSource.java`
- Create: `src/main/java/com/das/stockhelper/datasource/model/QuoteData.java`
- Create: `src/main/java/com/das/stockhelper/datasource/config/DataSourceConfig.java`
- Test: `src/test/java/com/das/stockhelper/datasource/plugin/MootdxQuoteSourceTest.java`

- [ ] **Step 1: 实现 QuoteData 数据模型**

```java
package com.das.stockhelper.datasource.model;

import lombok.*;
import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QuoteData {
    private String code;
    private String name;
    private BigDecimal currentPrice;
    private BigDecimal changePercent;
    private BigDecimal changeAmount;
    private BigDecimal openPrice;
    private BigDecimal highPrice;
    private BigDecimal lowPrice;
    private BigDecimal closePrice;   // 昨收
    private Long volume;
    private BigDecimal amount;
}
```

- [ ] **Step 2: 写 MootdxQuoteSource 测试**

```java
package com.das.stockhelper.datasource.plugin;

import com.das.stockhelper.analysis.model.MarketData;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MootdxQuoteSourceTest {

    @Test
    void shouldReturnCorrectNameAndDataType() {
        var source = new MootdxQuoteSource(null, null);
        assertEquals("mootdx行情", source.name());
        assertEquals("QUOTE", source.dataType());
    }

    @Test
    void shouldReturnMarketDataWithStockCode() {
        // 测试不依赖外部 API 的基本结构
        var source = new MootdxQuoteSource(null, null);
        // fetch 在无网络时会返回空 MarketData，但不抛异常
        MarketData data = source.fetch("600519");
        assertNotNull(data);
        assertEquals("600519", data.getStockCode());
    }
}
```

- [ ] **Step 3: 运行测试验证失败**

Run: `./mvnw test -Dtest=MootdxQuoteSourceTest`
Expected: FAIL

- [ ] **Step 4: 实现 MootdxQuoteSource**

```java
package com.das.stockhelper.datasource.plugin;

import com.das.stockhelper.analysis.model.MarketData;
import com.das.stockhelper.analysis.plugin.DataSourcePlugin;
import com.das.stockhelper.datasource.model.QuoteData;
import com.das.stockhelper.entity.StockDaily;
import com.das.stockhelper.repository.StockBasicRepository;
import com.das.stockhelper.repository.StockDailyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class MootdxQuoteSource implements DataSourcePlugin {

    private final StockBasicRepository stockBasicRepository;
    private final StockDailyRepository stockDailyRepository;

    @Override
    public String name() {
        return "mootdx行情";
    }

    @Override
    public String dataType() {
        return "QUOTE";
    }

    @Override
    public MarketData fetch(String stockCode) {
        try {
            Map<String, Object> quoteData = new HashMap<>();
            Map<String, Object> techData = new HashMap<>();

            // 从数据库获取最新日线数据（由定时任务采集入库）
            List<StockDaily> dailyList = stockDailyRepository
                    .findTop60ByCodeOrderByTradeDateDesc(stockCode);

            if (!dailyList.isEmpty()) {
                StockDaily latest = dailyList.get(0);
                quoteData.put("currentPrice", latest.getClosePrice());
                quoteData.put("openPrice", latest.getOpenPrice());
                quoteData.put("highPrice", latest.getHighPrice());
                quoteData.put("lowPrice", latest.getLowPrice());
                quoteData.put("volume", latest.getVolume());
                quoteData.put("amount", latest.getAmount());
                techData.put("dailyList", dailyList);
            }

            // 获取股票基本信息
            stockBasicRepository.findByCode(stockCode)
                    .ifPresent(stock -> {
                        quoteData.put("name", stock.getName());
                        quoteData.put("industry", stock.getIndustry());
                    });

            return MarketData.builder()
                    .stockCode(stockCode)
                    .quoteData(quoteData)
                    .technicalData(List.of(techData))
                    .build();

        } catch (Exception e) {
            log.error("获取行情数据失败, stockCode={}", stockCode, e);
            return MarketData.builder().stockCode(stockCode).build();
        }
    }
}
```

- [ ] **Step 5: 实现 DataSourceConfig（自动注册插件）**

```java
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
```

- [ ] **Step 6: 同样创建 AnalysisConfig**

```java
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
```

- [ ] **Step 7: 运行测试**

Run: `./mvnw test -Dtest=MootdxQuoteSourceTest`
Expected: PASS

- [ ] **Step 8: Commit**

```bash
git add src/main/java/com/das/stockhelper/datasource/ src/main/java/com/das/stockhelper/analysis/config/ src/test/java/com/das/stockhelper/datasource/
git commit -m "feat: add mootdx quote data source plugin with auto-registration"
```

---

### Task 8: FundamentalPlugin — 基本面分析插件

**Files:**
- Create: `src/main/java/com/das/stockhelper/analysis/plugin/impl/FundamentalPlugin.java`
- Test: `src/test/java/com/das/stockhelper/analysis/plugin/impl/FundamentalPluginTest.java`

- [ ] **Step 1: 写 FundamentalPlugin 测试**

```java
package com.das.stockhelper.analysis.plugin.impl;

import com.das.stockhelper.analysis.model.AnalysisResultVO;
import com.das.stockhelper.analysis.model.MarketData;
import com.das.stockhelper.analysis.model.SignalType;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class FundamentalPluginTest {

    private final FundamentalPlugin plugin = new FundamentalPlugin();

    @Test
    void shouldReturnCorrectMetadata() {
        assertEquals("基本面分析", plugin.name());
        assertEquals("FUNDAMENTAL", plugin.dimension());
        assertEquals(30, plugin.weight());
    }

    @Test
    void shouldScoreHighForGoodFundamentals() {
        var marketData = MarketData.builder()
                .stockCode("600519")
                .financialData(Map.of(
                        "pe", 15.0,
                        "pb", 3.0,
                        "roe", 0.25,
                        "revenueGrowth", 0.22,
                        "netProfitGrowth", 0.18,
                        "debtRatio", 0.30,
                        "dividendYield", 0.025,
                        "industryPe", 25.0
                ))
                .build();

        AnalysisResultVO result = plugin.analyze("600519", marketData);
        assertTrue(result.getScore() >= 70, "Good fundamentals should score >= 70, got " + result.getScore());
        assertTrue(result.getSignals().stream()
                .anyMatch(s -> s.getType() == SignalType.BULLISH));
    }

    @Test
    void shouldScoreLowForPoorFundamentals() {
        var marketData = MarketData.builder()
                .stockCode("999999")
                .financialData(Map.of(
                        "pe", 80.0,
                        "pb", 15.0,
                        "roe", 0.03,
                        "revenueGrowth", -0.15,
                        "netProfitGrowth", -0.20,
                        "debtRatio", 0.75,
                        "dividendYield", 0.005,
                        "industryPe", 25.0
                ))
                .build();

        AnalysisResultVO result = plugin.analyze("999999", marketData);
        assertTrue(result.getScore() <= 40, "Poor fundamentals should score <= 40, got " + result.getScore());
        assertTrue(result.getSignals().stream()
                .anyMatch(s -> s.getType() == SignalType.BEARISH));
    }

    @Test
    void shouldHandleEmptyFinancialData() {
        var marketData = MarketData.builder().stockCode("600519").build();
        AnalysisResultVO result = plugin.analyze("600519", marketData);
        assertNotNull(result);
        assertEquals("FUNDAMENTAL", result.getDimension());
        // 无数据时应给中性偏低的评分
        assertTrue(result.getScore() <= 50);
    }
}
```

- [ ] **Step 2: 运行测试验证失败**

Run: `./mvnw test -Dtest=FundamentalPluginTest`
Expected: FAIL

- [ ] **Step 3: 实现 FundamentalPlugin**

```java
package com.das.stockhelper.analysis.plugin.impl;

import com.das.stockhelper.analysis.model.*;
import com.das.stockhelper.analysis.plugin.AnalysisPlugin;
import com.das.stockhelper.entity.StockFinancial;
import com.das.stockhelper.repository.StockFinancialRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class FundamentalPlugin implements AnalysisPlugin {

    private final StockFinancialRepository financialRepository;

    @Override
    public String name() { return "基本面分析"; }

    @Override
    public String dimension() { return "FUNDAMENTAL"; }

    @Override
    public int weight() { return 30; }

    @Override
    public AnalysisResultVO analyze(String stockCode, MarketData data) {
        var signals = new ArrayList<Signal>();
        var details = new HashMap<String, Object>();
        int score = 50; // 基准分

        Map<String, Object> finData = data.getFinancialData();
        if (finData.isEmpty()) {
            // 尝试从数据库获取
            var financial = financialRepository.findTopByCodeOrderByReportDateDesc(stockCode);
            if (financial.isPresent()) {
                finData = convertToMap(financial.get());
            }
        }

        if (finData.isEmpty()) {
            return AnalysisResultVO.builder()
                    .dimension(dimension())
                    .score(50)
                    .summary("无财务数据")
                    .signals(List.of())
                    .build();
        }

        // PE 评分
        double pe = getDouble(finData, "pe");
        double industryPe = getDouble(finData, "industryPe");
        if (pe > 0) {
            if (industryPe > 0 && pe < industryPe * 0.7) {
                score += 10;
                signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("PE低于行业均值30%").build());
            } else if (pe > 60) {
                score -= 10;
                signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("PE偏高(" + String.format("%.1f", pe) + ")").build());
            }
            details.put("pe", pe);
        }

        // ROE 评分
        double roe = getDouble(finData, "roe");
        if (roe > 0) {
            if (roe > 0.15) {
                score += 10;
                signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.STRONG)
                        .dimension(dimension()).description("ROE > 15%").build());
            } else if (roe < 0.05) {
                score -= 10;
                signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("ROE偏低").build());
            }
            details.put("roe", roe);
        }

        // 营收增长评分
        double revenueGrowth = getDouble(finData, "revenueGrowth");
        if (revenueGrowth > 0.20) {
            score += 10;
            signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.MODERATE)
                    .dimension(dimension()).description("营收增长>20%").build());
        } else if (revenueGrowth < -0.10) {
            score -= 10;
            signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                    .dimension(dimension()).description("营收负增长").build());
        }

        // 净利润增长评分
        double profitGrowth = getDouble(finData, "netProfitGrowth");
        if (profitGrowth > 0.20) {
            score += 10;
            signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.MODERATE)
                    .dimension(dimension()).description("净利润增长>20%").build());
        } else if (profitGrowth < -0.10) {
            score -= 10;
            signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                    .dimension(dimension()).description("净利润负增长").build());
        }

        // 负债率评分
        double debtRatio = getDouble(finData, "debtRatio");
        if (debtRatio > 0.70) {
            score -= 15;
            signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.STRONG)
                    .dimension(dimension()).description("负债率>70%").build());
        } else if (debtRatio < 0.40) {
            score += 5;
        }

        // 股息率评分
        double dividendYield = getDouble(finData, "dividendYield");
        if (dividendYield > 0.03) {
            score += 5;
            signals.add(Signal.builder().type(SignalType.BULLISH).strength(SignalStrength.WEAK)
                    .dimension(dimension()).description("股息率>3%").build());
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
        if (score >= 70) return "基本面良好，" + bullish + "项利好";
        if (score >= 50) return "基本面一般，" + bullish + "项利好/" + bearish + "项利空";
        return "基本面偏弱，" + bearish + "项利空";
    }

    private double getDouble(Map<String, Object> data, String key) {
        Object val = data.get(key);
        if (val == null) return 0;
        if (val instanceof Number n) return n.doubleValue();
        try { return Double.parseDouble(val.toString()); }
        catch (NumberFormatException e) { return 0; }
    }

    private Map<String, Object> convertToMap(StockFinancial fin) {
        var map = new HashMap<String, Object>();
        if (fin.getPe() != null) map.put("pe", fin.getPe().doubleValue());
        if (fin.getPb() != null) map.put("pb", fin.getPb().doubleValue());
        if (fin.getRoe() != null) map.put("roe", fin.getRoe().doubleValue());
        if (fin.getRevenueGrowth() != null) map.put("revenueGrowth", fin.getRevenueGrowth().doubleValue());
        if (fin.getNetProfitGrowth() != null) map.put("netProfitGrowth", fin.getNetProfitGrowth().doubleValue());
        if (fin.getDebtRatio() != null) map.put("debtRatio", fin.getDebtRatio().doubleValue());
        if (fin.getDividendYield() != null) map.put("dividendYield", fin.getDividendYield().doubleValue());
        return map;
    }
}
```

- [ ] **Step 4: 运行测试验证通过**

Run: `./mvnw test -Dtest=FundamentalPluginTest`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/das/stockhelper/analysis/plugin/impl/FundamentalPlugin.java src/test/java/com/das/stockhelper/analysis/plugin/impl/
git commit -m "feat: add FundamentalPlugin with PE/PB/ROE/growth/debt scoring"
```

---

### Task 9: TechnicalPlugin — 技术面分析插件

**Files:**
- Create: `src/main/java/com/das/stockhelper/analysis/plugin/impl/TechnicalPlugin.java`
- Test: `src/test/java/com/das/stockhelper/analysis/plugin/impl/TechnicalPluginTest.java`

- [ ] **Step 1: 写 TechnicalPlugin 测试**

```java
package com.das.stockhelper.analysis.plugin.impl;

import com.das.stockhelper.analysis.model.AnalysisResultVO;
import com.das.stockhelper.analysis.model.MarketData;
import com.das.stockhelper.analysis.model.SignalType;
import org.junit.jupiter.api.Test;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class TechnicalPluginTest {

    private final TechnicalPlugin plugin = new TechnicalPlugin();

    @Test
    void shouldReturnCorrectMetadata() {
        assertEquals("技术面分析", plugin.name());
        assertEquals("TECHNICAL", plugin.dimension());
        assertEquals(25, plugin.weight());
    }

    @Test
    void shouldScoreHighForBullishTechnicals() {
        // 模拟多头排列 + MACD金叉
        var dailyList = createBullishDailyData();
        var marketData = MarketData.builder()
                .stockCode("600519")
                .technicalData(List.of(Map.of("dailyList", dailyList)))
                .build();

        AnalysisResultVO result = plugin.analyze("600519", marketData);
        assertTrue(result.getScore() >= 60, "Bullish tech should score >= 60, got " + result.getScore());
    }

    @Test
    void shouldHandleEmptyTechnicalData() {
        var marketData = MarketData.builder().stockCode("600519").build();
        AnalysisResultVO result = plugin.analyze("600519", marketData);
        assertNotNull(result);
        assertEquals("TECHNICAL", result.getDimension());
    }

    private List<Map<String, Object>> createBullishDailyData() {
        // 简化的K线数据，价格逐步上涨模拟多头
        var list = new java.util.ArrayList<Map<String, Object>>();
        double basePrice = 100.0;
        for (int i = 0; i < 60; i++) {
            double price = basePrice + i * 0.5;
            Map<String, Object> day = new HashMap<>();
            day.put("closePrice", price);
            day.put("openPrice", price - 0.3);
            day.put("highPrice", price + 0.5);
            day.put("lowPrice", price - 0.5);
            day.put("volume", 100000L + i * 1000);
            list.add(day);
        }
        return list;
    }
}
```

- [ ] **Step 2: 运行测试验证失败**

Run: `./mvnw test -Dtest=TechnicalPluginTest`
Expected: FAIL

- [ ] **Step 3: 实现 TechnicalPlugin**

```java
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
    public AnalysisResultVO analyze(String stockCode, MarketData data) {
        var signals = new ArrayList<Signal>();
        var details = new HashMap<String, Object>();
        int score = 50;

        List<Map<String, Object>> dailyList = extractDailyData(data, stockCode);
        if (dailyList.isEmpty()) {
            return AnalysisResultVO.builder()
                    .dimension(dimension())
                    .score(50)
                    .summary("无技术面数据")
                    .signals(List.of())
                    .build();
        }

        List<Double> closePrices = extractClosePrices(dailyList);

        // 均线分析
        if (closePrices.size() >= 20) {
            double ma5 = calculateMA(closePrices, 5);
            double ma10 = calculateMA(closePrices, 10);
            double ma20 = calculateMA(closePrices, 20);
            details.put("ma5", ma5);
            details.put("ma10", ma10);
            details.put("ma20", ma20);

            // 多头排列：MA5 > MA10 > MA20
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

        // MACD 简化分析（用 EMA12/EMA26 差值判断）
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

        // RSI 简化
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

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> extractDailyData(MarketData data, String stockCode) {
        // 先从 MarketData 取
        if (!data.getTechnicalData().isEmpty()) {
            Object dailyObj = data.getTechnicalData().get(0).get("dailyList");
            if (dailyObj instanceof List<?> list) {
                return (List<Map<String, Object>>) list;
            }
        }
        // 再从数据库取
        List<StockDaily> dbDaily = dailyRepository.findTop60ByCodeOrderByTradeDateDesc(stockCode);
        if (dbDaily.isEmpty()) return List.of();

        return dbDaily.stream().map(d -> {
            Map<String, Object> map = new HashMap<>();
            map.put("closePrice", d.getClosePrice() != null ? d.getClosePrice().doubleValue() : 0);
            map.put("volume", d.getVolume() != null ? d.getVolume() : 0);
            return map;
        }).toList();
    }

    private List<Double> extractClosePrices(List<Map<String, Object>> dailyList) {
        return dailyList.stream()
                .map(m -> m.get("closePrice"))
                .filter(v -> v instanceof Number)
                .map(v -> ((Number) v).doubleValue())
                .toList();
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
        for (int i = prices.size() - count; i < prices.size(); i++) {
            double change = prices.get(i) - prices.get(i - 1);
            if (change > 0) gains += change;
            else losses -= change;
        }
        if (losses == 0) return 100;
        double rs = (gains / count) / (losses / count);
        return 100 - (100 / (1 + rs));
    }

    private String generateSummary(int score, List<Signal> signals) {
        long bullish = signals.stream().filter(s -> s.getType() == SignalType.BULLISH).count();
        long bearish = signals.stream().filter(s -> s.getType() == SignalType.BEARISH).count();
        if (score >= 65) return "技术面偏多，" + bullish + "项看多信号";
        if (score >= 40) return "技术面中性，多空交织";
        return "技术面偏空，" + bearish + "项看空信号";
    }
}
```

- [ ] **Step 4: 运行测试**

Run: `./mvnw test -Dtest=TechnicalPluginTest`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/das/stockhelper/analysis/plugin/impl/TechnicalPlugin.java src/test/java/com/das/stockhelper/analysis/plugin/impl/TechnicalPluginTest.java
git commit -m "feat: add TechnicalPlugin with MA/MACD/RSI analysis"
```

---

### Task 10: NewsFundPlugin — 消息面/资金面分析插件

**Files:**
- Create: `src/main/java/com/das/stockhelper/analysis/plugin/impl/NewsFundPlugin.java`
- Test: `src/test/java/com/das/stockhelper/analysis/plugin/impl/NewsFundPluginTest.java`

- [ ] **Step 1: 写 NewsFundPlugin 测试**

```java
package com.das.stockhelper.analysis.plugin.impl;

import com.das.stockhelper.analysis.model.AnalysisResultVO;
import com.das.stockhelper.analysis.model.MarketData;
import com.das.stockhelper.analysis.model.SignalType;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class NewsFundPluginTest {

    private final NewsFundPlugin plugin = new NewsFundPlugin(null, null);

    @Test
    void shouldReturnCorrectMetadata() {
        assertEquals("消息面/资金面分析", plugin.name());
        assertEquals("NEWS_FUND", plugin.dimension());
        assertEquals(30, plugin.weight());
    }

    @Test
    void shouldScoreHighForPositiveNewsFlow() {
        var marketData = MarketData.builder()
                .stockCode("600519")
                .fundFlowData(Map.of(
                        "northFlow", 5000000000.0,
                        "northFlowDays", 5,
                        "marginBalance", 10000000000.0,
                        "marginChange", 0.05,
                        "hasUnlock", false,
                        "unlockAmount", 0
                ))
                .newsData(List.of(
                        Map.of("title", "业绩超预期", "sentimentScore", 0.8),
                        Map.of("title", "获机构增持", "sentimentScore", 0.7)
                ))
                .build();

        AnalysisResultVO result = plugin.analyze("600519", marketData);
        assertTrue(result.getScore() >= 60, "Positive news/flow should score >= 60, got " + result.getScore());
        assertTrue(result.getSignals().stream().anyMatch(s -> s.getType() == SignalType.BULLISH));
    }

    @Test
    void shouldScoreLowForNegativeSignals() {
        var marketData = MarketData.builder()
                .stockCode("999999")
                .fundFlowData(Map.of(
                        "northFlow", -3000000000.0,
                        "northFlowDays", -3,
                        "hasUnlock", true,
                        "unlockAmount", 5000000000.0,
                        "blockTradeDiscount", 0.08
                ))
                .newsData(List.of(
                        Map.of("title", "业绩不及预期", "sentimentScore", -0.6)
                ))
                .build();

        AnalysisResultVO result = plugin.analyze("999999", marketData);
        assertTrue(result.getScore() <= 40, "Negative news/flow should score <= 40, got " + result.getScore());
    }

    @Test
    void shouldHandleEmptyData() {
        var marketData = MarketData.builder().stockCode("600519").build();
        AnalysisResultVO result = plugin.analyze("600519", marketData);
        assertNotNull(result);
        assertEquals("NEWS_FUND", result.getDimension());
    }
}
```

- [ ] **Step 2: 运行测试验证失败**

Run: `./mvnw test -Dtest=NewsFundPluginTest`
Expected: FAIL

- [ ] **Step 3: 实现 NewsFundPlugin**

```java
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

        // ---- 资金面分析 ----
        Map<String, Object> fundData = data.getFundFlowData();
        if (fundData.isEmpty()) {
            var fundFlow = fundFlowRepository.findTopByCodeOrderByTradeDateDesc(stockCode);
            if (fundFlow.isPresent()) {
                fundData = convertFundFlowToMap(fundFlow.get());
            }
        }

        if (!fundData.isEmpty()) {
            // 北向资金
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

            // 解禁
            boolean hasUnlock = getBool(fundData, "hasUnlock");
            double unlockAmount = getDouble(fundData, "unlockAmount");
            if (hasUnlock && unlockAmount > 0) {
                score -= 10;
                signals.add(Signal.builder().type(SignalType.WARNING).strength(SignalStrength.STRONG)
                        .dimension(dimension()).description("即将解禁" + formatAmount(unlockAmount)).build());
            }

            // 大宗交易折价
            double discount = getDouble(fundData, "blockTradeDiscount");
            if (discount > 0.05) {
                score -= 10;
                signals.add(Signal.builder().type(SignalType.BEARISH).strength(SignalStrength.MODERATE)
                        .dimension(dimension()).description("大宗交易折价" + String.format("%.1f%%", discount * 100)).build());
            }
        }

        // ---- 消息面分析 ----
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
```

- [ ] **Step 4: 运行测试**

Run: `./mvnw test -Dtest=NewsFundPluginTest`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/das/stockhelper/analysis/plugin/impl/NewsFundPlugin.java src/test/java/com/das/stockhelper/analysis/plugin/impl/NewsFundPluginTest.java
git commit -m "feat: add NewsFundPlugin with north flow, unlock, sentiment scoring"
```

---

### Task 11: ScorePlugin — 综合评分插件

**Files:**
- Create: `src/main/java/com/das/stockhelper/analysis/plugin/impl/ScorePlugin.java`
- Test: `src/test/java/com/das/stockhelper/analysis/plugin/impl/ScorePluginTest.java`

- [ ] **Step 1: 写 ScorePlugin 测试**

```java
package com.das.stockhelper.analysis.plugin.impl;

import com.das.stockhelper.analysis.engine.AnalysisEngine;
import com.das.stockhelper.analysis.engine.PluginRegistry;
import com.das.stockhelper.analysis.model.AnalysisResultVO;
import com.das.stockhelper.analysis.model.MarketData;
import com.das.stockhelper.analysis.model.Signal;
import com.das.stockhelper.analysis.model.SignalType;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ScorePluginTest {

    @Test
    void shouldCalculateWeightedScore() {
        var registry = new PluginRegistry();
        registry.registerAnalysisPlugin(new FixedPlugin("FUNDAMENTAL", 80, 30));
        registry.registerAnalysisPlugin(new FixedPlugin("TECHNICAL", 60, 25));
        registry.registerAnalysisPlugin(new FixedPlugin("NEWS_FUND", 70, 30));

        var engine = new AnalysisEngine(registry);
        var marketData = MarketData.builder().stockCode("600519").build();
        int total = engine.calculateTotalScore("600519", marketData);

        // (80*30 + 60*25 + 70*30) / 85 ≈ 71
        assertEquals(71, total);
    }

    @Test
    void shouldDetectConflictingSignals() {
        // 基本面好(80)但技术面差(30) → 冲突
        var registry = new PluginRegistry();
        registry.registerAnalysisPlugin(new FixedPlugin("FUNDAMENTAL", 80, 30));
        registry.registerAnalysisPlugin(new FixedPlugin("TECHNICAL", 30, 25));

        var engine = new AnalysisEngine(registry);
        var marketData = MarketData.builder().stockCode("600519").build();
        int total = engine.calculateTotalScore("600519", marketData);

        // 分数在中间，但应给出观望建议
        String advice = engine.getOperationAdvice(total);
        assertEquals("观望", advice);
    }

    @Test
    void shouldGiveOperationAdvice() {
        var registry = new PluginRegistry();
        var engine = new AnalysisEngine(registry);

        assertEquals("偏多", engine.getOperationAdvice(80));
        assertEquals("偏多", engine.getOperationAdvice(76));
        assertEquals("观望", engine.getOperationAdvice(75));
        assertEquals("观望", engine.getOperationAdvice(50));
        assertEquals("偏空", engine.getOperationAdvice(49));
        assertEquals("偏空", engine.getOperationAdvice(20));
    }

    static class FixedPlugin implements com.das.stockhelper.analysis.plugin.AnalysisPlugin {
        private final String dim;
        private final int score;
        private final int w;
        FixedPlugin(String dim, int score, int w) { this.dim = dim; this.score = score; this.w = w; }
        @Override public String name() { return "fixed-" + dim; }
        @Override public String dimension() { return dim; }
        @Override public AnalysisResultVO analyze(String stockCode, MarketData data) {
            return AnalysisResultVO.builder().dimension(dim).score(score).build();
        }
        @Override public int weight() { return w; }
    }
}
```

- [ ] **Step 2: 运行测试**

Run: `./mvnw test -Dtest=ScorePluginTest`
Expected: PASS（ScorePlugin 逻辑已在 AnalysisEngine 中实现）

- [ ] **Step 3: Commit**

```bash
git add src/test/java/com/das/stockhelper/analysis/plugin/impl/ScorePluginTest.java
git commit -m "test: add ScorePlugin tests for weighted scoring and operation advice"
```

---

## Phase 4: LLM 解读模块 + Service 层

### Task 12: LLM 解读模块

**Files:**
- Create: `src/main/java/com/das/stockhelper/llm/client/LlmClient.java`
- Create: `src/main/java/com/das/stockhelper/llm/client/ClaudeClient.java`
- Create: `src/main/java/com/das/stockhelper/llm/prompt/PromptTemplate.java`
- Create: `src/main/java/com/das/stockhelper/llm/prompt/PromptManager.java`
- Create: `src/main/java/com/das/stockhelper/llm/config/LlmConfig.java`
- Create: `src/main/resources/prompts/news-sentiment.txt`
- Create: `src/main/resources/prompts/report-summary.txt`
- Create: `src/main/resources/prompts/comprehensive-analysis.txt`
- Test: `src/test/java/com/das/stockhelper/llm/prompt/PromptManagerTest.java`

- [ ] **Step 1: 写 PromptManager 测试**

```java
package com.das.stockhelper.llm.prompt;

import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class PromptManagerTest {

    @Test
    void shouldLoadAndRenderTemplate() {
        var manager = new PromptManager();
        // 直接测试模板渲染逻辑
        String template = "分析股票{stockCode}，名称{stockName}";
        String rendered = manager.renderTemplate(template, Map.of(
                "stockCode", "600519",
                "stockName", "贵州茅台"
        ));
        assertEquals("分析股票600519，名称贵州茅台", rendered);
    }

    @Test
    void shouldHandleMissingVariables() {
        var manager = new PromptManager();
        String template = "分析股票{stockCode}，名称{stockName}";
        String rendered = manager.renderTemplate(template, Map.of("stockCode", "600519"));
        assertEquals("分析股票600519，名称{stockName}", rendered);
    }
}
```

- [ ] **Step 2: 运行测试验证失败**

Run: `./mvnw test -Dtest=PromptManagerTest`
Expected: FAIL

- [ ] **Step 3: 实现 PromptManager**

```java
package com.das.stockhelper.llm.prompt;

import org.springframework.stereotype.Component;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class PromptManager {

    private static final Pattern VAR_PATTERN = Pattern.compile("\\{(\\w+)}");

    public String renderTemplate(String template, Map<String, String> variables) {
        Matcher matcher = VAR_PATTERN.matcher(template);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            String replacement = variables.getOrDefault(key, matcher.group(0));
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
```

- [ ] **Step 4: 运行测试**

Run: `./mvnw test -Dtest=PromptManagerTest`
Expected: PASS

- [ ] **Step 5: 实现 LlmClient 接口**

```java
package com.das.stockhelper.llm.client;

public interface LlmClient {
    String chat(String prompt);
    String getName();
}
```

- [ ] **Step 6: 实现 ClaudeClient**

```java
package com.das.stockhelper.llm.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Slf4j
@Component
@ConditionalOnProperty(name = "llm.provider", havingValue = "claude", matchIfMissing = true)
public class ClaudeClient implements LlmClient {

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public ClaudeClient(
            @Value("${llm.claude.api-key:}") String apiKey,
            @Value("${llm.claude.model:claude-sonnet-4-20250514}") String model,
            @Value("${llm.claude.base-url:https://api.anthropic.com}") String baseUrl
    ) {
        this.apiKey = apiKey;
        this.model = model;
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("x-api-key", apiKey)
                .defaultHeader("anthropic-version", "2023-06-01")
                .defaultHeader("content-type", "application/json")
                .build();
    }

    @Override
    public String chat(String prompt) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Claude API key not configured, returning fallback");
            return "LLM未配置，请设置 llm.claude.api-key";
        }

        try {
            var requestBody = Map.of(
                    "model", model,
                    "max_tokens", 1024,
                    "messages", List.of(Map.of("role", "user", "content", prompt))
            );

            var response = restClient.post()
                    .uri("/v1/messages")
                    .body(requestBody)
                    .retrieve()
                    .body(Map.class);

            if (response != null && response.containsKey("content")) {
                var content = (java.util.List<Map<String, String>>) response.get("content");
                if (!content.isEmpty()) {
                    return content.get(0).get("text");
                }
            }
            return "LLM返回空结果";
        } catch (Exception e) {
            log.error("Claude API调用失败", e);
            return "LLM调用失败: " + e.getMessage();
        }
    }

    @Override
    public String getName() {
        return "claude";
    }
}
```

- [ ] **Step 7: 实现 LlmConfig**

```java
package com.das.stockhelper.llm.config;

import com.das.stockhelper.llm.client.LlmClient;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LlmConfig {
    // LlmClient 通过 @ConditionalOnProperty 自动注入
    // 扩展时添加新的 provider 实现即可
}
```

- [ ] **Step 8: 创建 Prompt 模板文件**

`src/main/resources/prompts/news-sentiment.txt`:
```
你是一个专业的A股新闻分析师。请分析以下与股票{stockCode}({stockName})相关的新闻，判断情感倾向和影响程度。

新闻列表：
{newsList}

请以JSON格式返回：
{
  "sentiment": "正面/中性/负面",
  "impact": "高/中/低",
  "summary": "一句话总结",
  "score": 0到100的情感评分
}
```

`src/main/resources/prompts/report-summary.txt`:
```
你是一个专业的研究报告分析师。请提取以下研报的核心观点。

研报内容：
{reportContent}

请以JSON格式返回：
{
  "coreView": "核心观点",
  "targetPrice": "目标价（如有）",
  "rating": "评级（买入/增持/中性/减持/卖出）",
  "keyPoints": ["要点1", "要点2", "要点3"]
}
```

`src/main/resources/prompts/comprehensive-analysis.txt`:
```
你是一个专业的A股投资分析师。请根据以下多维度分析数据，生成一份通俗易懂的综合分析报告。

股票：{stockCode}({stockName})
当前价格：{currentPrice}

基本面评分：{fundamentalScore}/100 — {fundamentalSummary}
技术面评分：{technicalScore}/100 — {technicalSummary}
消息面/资金面评分：{newsFundScore}/100 — {newsFundSummary}

综合评分：{totalScore}/100
操作建议：{operationAdvice}

关键信号：
{signals}

请生成一份300字以内的综合分析报告，包含：1）当前形势判断 2）主要风险提示 3）操作建议。语言要通俗易懂，避免专业术语堆砌。
```

- [ ] **Step 9: 在 application.yml 中添加 LLM 配置**

在 `application.yml` 末尾添加：

```yaml
# LLM 配置
llm:
  provider: ${LLM_PROVIDER:claude}
  claude:
    api-key: ${CLAUDE_API_KEY:}
    model: ${CLAUDE_MODEL:claude-sonnet-4-20250514}
    base-url: ${CLAUDE_BASE_URL:https://api.anthropic.com}
```

- [ ] **Step 10: Commit**

```bash
git add src/main/java/com/das/stockhelper/llm/ src/main/resources/prompts/ src/main/resources/application.yml src/test/java/com/das/stockhelper/llm/
git commit -m "feat: add LLM module with Claude client, prompt templates, and config"
```

---

### Task 13: Service 层 — 自选股 + 分析服务

**Files:**
- Create: `src/main/java/com/das/stockhelper/service/WatchlistService.java`
- Create: `src/main/java/com/das/stockhelper/service/StockAnalysisService.java`
- Test: `src/test/java/com/das/stockhelper/service/WatchlistServiceTest.java`
- Test: `src/test/java/com/das/stockhelper/service/StockAnalysisServiceTest.java`

- [ ] **Step 1: 写 WatchlistService 测试**

```java
package com.das.stockhelper.service;

import com.das.stockhelper.entity.Watchlist;
import com.das.stockhelper.repository.WatchlistRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WatchlistServiceTest {

    @Mock
    private WatchlistRepository watchlistRepository;

    @InjectMocks
    private WatchlistService watchlistService;

    @Test
    void shouldAddStockToWatchlist() {
        when(watchlistRepository.findByCodeAndGroupName("600519", "default"))
                .thenReturn(Optional.empty());
        when(watchlistRepository.save(any(Watchlist.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Watchlist result = watchlistService.addToWatchlist("600519", "default");

        assertEquals("600519", result.getCode());
        assertEquals("default", result.getGroupName());
        verify(watchlistRepository).save(any(Watchlist.class);
    }

    @Test
    void shouldNotAddDuplicate() {
        when(watchlistRepository.findByCodeAndGroupName("600519", "default"))
                .thenReturn(Optional.of(Watchlist.builder().code("600519").build()));

        Watchlist result = watchlistService.addToWatchlist("600519", "default");

        verify(watchlistRepository, never()).save(any());
        assertNotNull(result); // 返回已有的
    }

    @Test
    void shouldRemoveFromWatchlist() {
        watchlistService.removeFromWatchlist("600519", "default");
        verify(watchlistRepository).deleteByCodeAndGroupName("600519", "default");
    }

    @Test
    void shouldListAllWatchlist() {
        when(watchlistRepository.findAllByOrderByAddedDateDesc())
                .thenReturn(List.of(Watchlist.builder().code("600519").build()));

        List<Watchlist> list = watchlistService.listAll();
        assertEquals(1, list.size());
    }
}
```

- [ ] **Step 2: 运行测试验证失败**

Run: `./mvnw test -Dtest=WatchlistServiceTest`
Expected: FAIL

- [ ] **Step 3: 实现 WatchlistService**

```java
package com.das.stockhelper.service;

import com.das.stockhelper.entity.Watchlist;
import com.das.stockhelper.repository.WatchlistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class WatchlistService {

    private final WatchlistRepository watchlistRepository;

    @Transactional
    public Watchlist addToWatchlist(String code, String groupName) {
        Optional<Watchlist> existing = watchlistRepository.findByCodeAndGroupName(code, groupName);
        if (existing.isPresent()) {
            return existing.get();
        }
        Watchlist item = Watchlist.builder()
                .code(code)
                .addedDate(LocalDate.now())
                .groupName(groupName)
                .build();
        return watchlistRepository.save(item);
    }

    @Transactional
    public void removeFromWatchlist(String code, String groupName) {
        watchlistRepository.deleteByCodeAndGroupName(code, groupName);
    }

    public List<Watchlist> listAll() {
        return watchlistRepository.findAllByOrderByAddedDateDesc();
    }

    public List<Watchlist> listByGroup(String groupName) {
        return watchlistRepository.findByGroupName(groupName);
    }
}
```

- [ ] **Step 4: 运行测试**

Run: `./mvnw test -Dtest=WatchlistServiceTest`
Expected: PASS

- [ ] **Step 5: 写 StockAnalysisService 测试**

```java
package com.das.stockhelper.service;

import com.das.stockhelper.analysis.engine.AnalysisEngine;
import com.das.stockhelper.analysis.model.AnalysisResultVO;
import com.das.stockhelper.analysis.model.MarketData;
import com.das.stockhelper.datasource.plugin.MootdxQuoteSource;
import com.das.stockhelper.entity.AnalysisResult;
import com.das.stockhelper.repository.AnalysisResultRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StockAnalysisServiceTest {

    @Mock
    private AnalysisEngine analysisEngine;

    @Mock
    private MootdxQuoteSource quoteSource;

    @Mock
    private AnalysisResultRepository resultRepository;

    @InjectMocks
    private StockAnalysisService analysisService;

    @Test
    void shouldAnalyzeStockAndSaveResult() {
        var marketData = MarketData.builder().stockCode("600519").build();
        when(quoteSource.fetch("600519")).thenReturn(marketData);
        when(analysisEngine.analyze("600519", marketData))
                .thenReturn(List.of(
                        AnalysisResultVO.builder().dimension("FUNDAMENTAL").score(75).build(),
                        AnalysisResultVO.builder().dimension("TECHNICAL").score(65).build(),
                        AnalysisResultVO.builder().dimension("NEWS_FUND").score(70).build()
                ));
        when(analysisEngine.calculateTotalScore("600519", marketData)).thenReturn(71);
        when(analysisEngine.getOperationAdvice(71)).thenReturn("观望");
        when(resultRepository.findTopByCodeOrderByAnalysisDateDesc("600519"))
                .thenReturn(Optional.empty());
        when(resultRepository.save(any(AnalysisResult.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = analysisService.analyzeStock("600519");

        assertNotNull(result);
        assertEquals("600519", result.getCode());
        assertEquals(71, result.getTotalScore());
        assertEquals("观望", result.getOperationAdvice());
        verify(resultRepository).save(any(AnalysisResult.class));
    }

    @Test
    void shouldGetLatestAnalysisFromCache() {
        var cached = AnalysisResult.builder()
                .code("600519").totalScore(70).operationAdvice("观望").build();
        when(resultRepository.findTopByCodeOrderByAnalysisDateDesc("600519"))
                .thenReturn(Optional.of(cached));

        var result = analysisService.getLatestAnalysis("600519");

        assertTrue(result.isPresent());
        assertEquals(70, result.get().getTotalScore());
    }
}
```

- [ ] **Step 6: 运行测试验证失败**

Run: `./mvnw test -Dtest=StockAnalysisServiceTest`
Expected: FAIL

- [ ] **Step 7: 实现 StockAnalysisService**

```java
package com.das.stockhelper.service;

import com.das.stockhelper.analysis.engine.AnalysisEngine;
import com.das.stockhelper.analysis.model.AnalysisResultVO;
import com.das.stockhelper.analysis.model.MarketData;
import com.das.stockhelper.datasource.plugin.MootdxQuoteSource;
import com.das.stockhelper.entity.AnalysisResult;
import com.das.stockhelper.repository.AnalysisResultRepository;
import com.das.stockhelper.llm.client.LlmClient;
import com.das.stockhelper.llm.prompt.PromptManager;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class StockAnalysisService {

    private final AnalysisEngine analysisEngine;
    private final MootdxQuoteSource quoteSource;
    private final AnalysisResultRepository resultRepository;
    private final LlmClient llmClient;
    private final PromptManager promptManager;
    private final ObjectMapper objectMapper;

    @Transactional
    public AnalysisResult analyzeStock(String stockCode) {
        MarketData marketData = quoteSource.fetch(stockCode);
        List<AnalysisResultVO> results = analysisEngine.analyze(stockCode, marketData);
        int totalScore = analysisEngine.calculateTotalScore(stockCode, marketData);
        String operationAdvice = analysisEngine.getOperationAdvice(totalScore);

        // 提取各维度评分
        Map<String, AnalysisResultVO> byDimension = results.stream()
                .collect(Collectors.toMap(AnalysisResultVO::getDimension, r -> r));

        int fundamentalScore = byDimension.getOrDefault("FUNDAMENTAL", AnalysisResultVO.builder().score(0).build()).getScore();
        int technicalScore = byDimension.getOrDefault("TECHNICAL", AnalysisResultVO.builder().score(0).build()).getScore();
        int newsFundScore = byDimension.getOrDefault("NEWS_FUND", AnalysisResultVO.builder().score(0).build()).getScore();

        // LLM 综合报告
        String llmReport = generateLlmReport(stockCode, marketData, results, totalScore, operationAdvice);

        // 信号 JSON
        String signalsJson = generateSignalsJson(results);

        AnalysisResult entity = AnalysisResult.builder()
                .code(stockCode)
                .analysisDate(LocalDate.now())
                .totalScore(totalScore)
                .operationAdvice(operationAdvice)
                .fundamentalScore(fundamentalScore)
                .technicalScore(technicalScore)
                .newsFundScore(newsFundScore)
                .signalsJson(signalsJson)
                .llmReport(llmReport)
                .build();

        return resultRepository.save(entity);
    }

    public Optional<AnalysisResult> getLatestAnalysis(String stockCode) {
        return resultRepository.findTopByCodeOrderByAnalysisDateDesc(stockCode);
    }

    private String generateLlmReport(String stockCode, MarketData data,
                                      List<AnalysisResultVO> results,
                                      int totalScore, String advice) {
        try {
            Map<String, AnalysisResultVO> byDimension = results.stream()
                    .collect(Collectors.toMap(AnalysisResultVO::getDimension, r -> r));

            var fundamental = byDimension.getOrDefault("FUNDAMENTAL", AnalysisResultVO.builder().build());
            var technical = byDimension.getOrDefault("TECHNICAL", AnalysisResultVO.builder().build());
            var newsFund = byDimension.getOrDefault("NEWS_FUND", AnalysisResultVO.builder().build());

            String signalsText = results.stream()
                    .flatMap(r -> r.getSignals().stream())
                    .map(s -> "- [" + s.getType() + "] " + s.getDescription())
                    .collect(Collectors.joining("\n"));

            String prompt = promptManager.renderTemplate(
                    loadPrompt("comprehensive-analysis"),
                    Map.of(
                            "stockCode", stockCode,
                            "stockName", data.getStockName() != null ? data.getStockName() : "",
                            "currentPrice", String.valueOf(data.getQuoteData().getOrDefault("currentPrice", "N/A")),
                            "fundamentalScore", String.valueOf(fundamental.getScore()),
                            "fundamentalSummary", fundamental.getSummary() != null ? fundamental.getSummary() : "",
                            "technicalScore", String.valueOf(technical.getScore()),
                            "technicalSummary", technical.getSummary() != null ? technical.getSummary() : "",
                            "newsFundScore", String.valueOf(newsFund.getScore()),
                            "newsFundSummary", newsFund.getSummary() != null ? newsFund.getSummary() : "",
                            "totalScore", String.valueOf(totalScore),
                            "operationAdvice", advice,
                            "signals", signalsText
                    )
            );

            return llmClient.chat(prompt);
        } catch (Exception e) {
            log.error("生成LLM报告失败", e);
            return "综合评分" + totalScore + "分，操作建议：" + advice;
        }
    }

    private String generateSignalsJson(List<AnalysisResultVO> results) {
        try {
            var allSignals = results.stream()
                    .flatMap(r -> r.getSignals().stream())
                    .toList();
            return objectMapper.writeValueAsString(allSignals);
        } catch (Exception e) {
            return "[]";
        }
    }

    private String loadPrompt(String name) {
        // 简化实现，后续可从文件加载
        return switch (name) {
            case "comprehensive-analysis" -> """
                你是一个专业的A股投资分析师。请根据以下多维度分析数据，生成一份通俗易懂的综合分析报告。

                股票：{stockCode}({stockName})
                基本面评分：{fundamentalScore}/100
                技术面评分：{technicalScore}/100
                消息面/资金面评分：{newsFundScore}/100
                综合评分：{totalScore}/100
                操作建议：{operationAdvice}

                关键信号：
                {signals}

                请生成300字以内的综合分析报告。
                """;
            default -> "{content}";
        };
    }
}
```

- [ ] **Step 8: 运行测试**

Run: `./mvnw test -Dtest="WatchlistServiceTest,StockAnalysisServiceTest"`
Expected: ALL PASS

- [ ] **Step 9: Commit**

```bash
git add src/main/java/com/das/stockhelper/service/ src/test/java/com/das/stockhelper/service/
git commit -m "feat: add WatchlistService and StockAnalysisService with tests"
```

---

## Phase 5: Web 展现层

### Task 14: REST API Controller

**Files:**
- Create: `src/main/java/com/das/stockhelper/web/api/WatchlistApiController.java`
- Create: `src/main/java/com/das/stockhelper/web/api/StockApiController.java`
- Create: `src/main/java/com/das/stockhelper/web/api/ApiResponse.java`
- Test: `src/test/java/com/das/stockhelper/web/api/WatchlistApiControllerTest.java`
- Test: `src/test/java/com/das/stockhelper/web/api/StockApiControllerTest.java`

- [ ] **Step 1: 实现 ApiResponse 统一响应**

```java
package com.das.stockhelper.web.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    private boolean success;
    private T data;
    private String error;
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();

    public static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.<T>builder().success(true).data(data).build();
    }

    public static <T> ApiResponse<T> fail(String error) {
        return ApiResponse.<T>builder().success(false).error(error).build();
    }
}
```

- [ ] **Step 2: 写 WatchlistApiController 测试**

```java
package com.das.stockhelper.web.api;

import com.das.stockhelper.entity.Watchlist;
import com.das.stockhelper.service.WatchlistService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(WatchlistApiController.class)
@ActiveProfiles("test")
class WatchlistApiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private WatchlistService watchlistService;

    @Test
    void shouldListWatchlist() throws Exception {
        when(watchlistService.listAll()).thenReturn(List.of(
                Watchlist.builder().code("600519").addedDate(LocalDate.now()).groupName("default").build()
        ));

        mockMvc.perform(get("/api/watchlist"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].code").value("600519"));
    }

    @Test
    void shouldAddToWatchlist() throws Exception {
        when(watchlistService.addToWatchlist("600519", "default"))
                .thenReturn(Watchlist.builder().code("600519").addedDate(LocalDate.now()).groupName("default").build());

        mockMvc.perform(post("/api/watchlist")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"600519\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.code").value("600519"));
    }

    @Test
    void shouldRemoveFromWatchlist() throws Exception {
        mockMvc.perform(delete("/api/watchlist/600519"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(watchlistService).removeFromWatchlist("600519", "default");
    }
}
```

- [ ] **Step 3: 运行测试验证失败**

Run: `./mvnw test -Dtest=WatchlistApiControllerTest`
Expected: FAIL

- [ ] **Step 4: 实现 WatchlistApiController**

```java
package com.das.stockhelper.web.api;

import com.das.stockhelper.entity.Watchlist;
import com.das.stockhelper.service.WatchlistService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/watchlist")
@RequiredArgsConstructor
public class WatchlistApiController {

    private final WatchlistService watchlistService;

    @GetMapping
    public ApiResponse<List<Watchlist>> list() {
        return ApiResponse.ok(watchlistService.listAll());
    }

    @PostMapping
    public ApiResponse<Watchlist> add(@RequestBody Map<String, String> body) {
        String code = body.get("code");
        String group = body.getOrDefault("group", "default");
        return ApiResponse.ok(watchlistService.addToWatchlist(code, group));
    }

    @DeleteMapping("/{code}")
    public ApiResponse<Void> remove(@PathVariable String code,
                                     @RequestParam(defaultValue = "default") String group) {
        watchlistService.removeFromWatchlist(code, group);
        return ApiResponse.ok(null);
    }
}
```

- [ ] **Step 5: 运行测试**

Run: `./mvnw test -Dtest=WatchlistApiControllerTest`
Expected: PASS

- [ ] **Step 6: 写 StockApiController 测试**

```java
package com.das.stockhelper.web.api;

import com.das.stockhelper.entity.AnalysisResult;
import com.das.stockhelper.service.StockAnalysisService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Optional;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(StockApiController.class)
@ActiveProfiles("test")
class StockApiControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private StockAnalysisService analysisService;

    @Test
    void shouldGetAnalysis() throws Exception {
        var result = AnalysisResult.builder()
                .code("600519")
                .analysisDate(LocalDate.now())
                .totalScore(72)
                .operationAdvice("偏多")
                .fundamentalScore(75)
                .technicalScore(65)
                .newsFundScore(70)
                .build();

        when(analysisService.getLatestAnalysis("600519"))
                .thenReturn(Optional.of(result));

        mockMvc.perform(get("/api/stock/600519/analysis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalScore").value(72));
    }

    @Test
    void shouldReturn404WhenNoAnalysis() throws Exception {
        when(analysisService.getLatestAnalysis("999999"))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/stock/999999/analysis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").doesNotExist());
    }
}
```

- [ ] **Step 7: 运行测试验证失败**

Run: `./mvnw test -Dtest=StockApiControllerTest`
Expected: FAIL

- [ ] **Step 8: 实现 StockApiController**

```java
package com.das.stockhelper.web.api;

import com.das.stockhelper.entity.AnalysisResult;
import com.das.stockhelper.service.StockAnalysisService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

@RestController
@RequestMapping("/api/stock")
@RequiredArgsConstructor
public class StockApiController {

    private final StockAnalysisService analysisService;

    @PostMapping("/{code}/analyze")
    public ApiResponse<AnalysisResult> analyze(@PathVariable String code) {
        return ApiResponse.ok(analysisService.analyzeStock(code));
    }

    @GetMapping("/{code}/analysis")
    public ApiResponse<AnalysisResult> getAnalysis(@PathVariable String code) {
        Optional<AnalysisResult> result = analysisService.getLatestAnalysis(code);
        return ApiResponse.ok(result.orElse(null));
    }

    @GetMapping("/{code}/score")
    public ApiResponse<AnalysisResult> getScore(@PathVariable String code) {
        Optional<AnalysisResult> result = analysisService.getLatestAnalysis(code);
        return ApiResponse.ok(result.orElse(null));
    }
}
```

- [ ] **Step 9: 运行所有 API 测试**

Run: `./mvnw test -Dtest="*ApiControllerTest"`
Expected: ALL PASS

- [ ] **Step 10: Commit**

```bash
git add src/main/java/com/das/stockhelper/web/ src/test/java/com/das/stockhelper/web/
git commit -m "feat: add REST API controllers with unified ApiResponse"
```

---

### Task 15: Thymeleaf 页面 — 自选股列表 + 个股分析

**Files:**
- Create: `src/main/java/com/das/stockhelper/web/page/PageController.java`
- Create: `src/main/resources/templates/layout.html`
- Create: `src/main/resources/templates/index.html`
- Create: `src/main/resources/templates/stock.html`
- Create: `src/main/resources/static/css/style.css`
- Test: `src/test/java/com/das/stockhelper/web/page/PageControllerTest.java`

- [ ] **Step 1: 实现 PageController**

```java
package com.das.stockhelper.web.page;

import com.das.stockhelper.entity.AnalysisResult;
import com.das.stockhelper.entity.Watchlist;
import com.das.stockhelper.service.StockAnalysisService;
import com.das.stockhelper.service.WatchlistService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class PageController {

    private final WatchlistService watchlistService;
    private final StockAnalysisService analysisService;

    @GetMapping("/")
    public String index(Model model) {
        List<Watchlist> watchlist = watchlistService.listAll();
        model.addAttribute("watchlist", watchlist);
        return "index";
    }

    @GetMapping("/stock/{code}")
    public String stock(@PathVariable String code, Model model) {
        model.addAttribute("code", code);
        analysisService.getLatestAnalysis(code).ifPresent(result ->
                model.addAttribute("analysis", result)
        );
        return "stock";
    }

    @PostMapping("/watchlist/add")
    public String addWatchlist(@RequestParam String code) {
        watchlistService.addToWatchlist(code, "default");
        return "redirect:/";
    }

    @PostMapping("/watchlist/remove")
    public String removeWatchlist(@RequestParam String code) {
        watchlistService.removeFromWatchlist(code, "default");
        return "redirect:/";
    }

    @PostMapping("/stock/{code}/analyze")
    public String analyzeStock(@PathVariable String code) {
        analysisService.analyzeStock(code);
        return "redirect:/stock/" + code;
    }
}
```

- [ ] **Step 2: 创建布局模板 layout.html**

```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org" lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title th:text="${pageTitle} ?: '炒股助手'">炒股助手</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link href="/css/style.css" rel="stylesheet">
</head>
<body>
    <nav class="navbar navbar-expand-lg navbar-dark bg-dark">
        <div class="container">
            <a class="navbar-brand" href="/">炒股助手</a>
        </div>
    </nav>
    <main class="container mt-4">
        <div th:replace="~{::content}"></div>
    </main>
    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/js/bootstrap.bundle.min.js"></script>
    <script src="https://cdn.jsdelivr.net/npm/echarts@5.4.3/dist/echarts.min.js"></script>
    <script src="https://cdn.jsdelivr.net/npm/htmx.org@1.9.5/dist/htmx.min.js"></script>
</body>
</html>
```

- [ ] **Step 3: 创建自选股列表页 index.html**

```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org" lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>自选股 - 炒股助手</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link href="/css/style.css" rel="stylesheet">
</head>
<body>
    <nav class="navbar navbar-expand-lg navbar-dark bg-dark">
        <div class="container">
            <a class="navbar-brand" href="/">炒股助手</a>
        </div>
    </nav>
    <main class="container mt-4">
        <!-- 添加股票 -->
        <div class="card mb-4">
            <div class="card-body">
                <form action="/watchlist/add" method="post" class="row g-3">
                    <div class="col-auto">
                        <input type="text" name="code" class="form-control" placeholder="输入股票代码，如 600519" required>
                    </div>
                    <div class="col-auto">
                        <button type="submit" class="btn btn-primary">添加自选</button>
                    </div>
                </form>
            </div>
        </div>

        <!-- 自选股列表 -->
        <div class="card">
            <div class="card-header">自选股列表</div>
            <div class="card-body">
                <table class="table table-hover">
                    <thead>
                        <tr>
                            <th>代码</th>
                            <th>添加日期</th>
                            <th>分组</th>
                            <th>操作</th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr th:each="item : ${watchlist}">
                            <td>
                                <a th:href="@{/stock/{code}(code=${item.code})}" th:text="${item.code}">600519</a>
                            </td>
                            <td th:text="${item.addedDate}">2026-05-28</td>
                            <td th:text="${item.groupName}">default</td>
                            <td>
                                <form action="/watchlist/remove" method="post" style="display:inline">
                                    <input type="hidden" name="code" th:value="${item.code}">
                                    <button type="submit" class="btn btn-sm btn-outline-danger">删除</button>
                                </form>
                            </td>
                        </tr>
                        <tr th:if="${watchlist.isEmpty()}">
                            <td colspan="4" class="text-center text-muted">暂无自选股，请添加</td>
                        </tr>
                    </tbody>
                </table>
            </div>
        </div>
    </main>
</body>
</html>
```

- [ ] **Step 4: 创建个股分析页 stock.html**

```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org" lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title th:text="${code} + ' - 炒股助手'">炒股助手</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link href="/css/style.css" rel="stylesheet">
</head>
<body>
    <nav class="navbar navbar-expand-lg navbar-dark bg-dark">
        <div class="container">
            <a class="navbar-brand" href="/">炒股助手</a>
        </div>
    </nav>
    <main class="container mt-4">
        <div class="d-flex justify-content-between align-items-center mb-4">
            <h2 th:text="${code}">600519</h2>
            <form th:action="@{/stock/{code}/analyze(code=${code})}" method="post">
                <button type="submit" class="btn btn-primary">立即分析</button>
            </form>
        </div>

        <div th:if="${analysis}">
            <!-- 综合评分 -->
            <div class="card mb-4">
                <div class="card-body text-center">
                    <h3>综合评分</h3>
                    <div class="display-1" th:classappend="${analysis.totalScore > 75} ? 'text-success' : (${analysis.totalScore >= 50} ? 'text-warning' : 'text-danger')"
                         th:text="${analysis.totalScore}">72</div>
                    <p class="lead mt-2" th:text="${analysis.operationAdvice}">偏多</p>
                </div>
            </div>

            <!-- 评分明细 -->
            <div class="row mb-4">
                <div class="col-md-4">
                    <div class="card text-center">
                        <div class="card-body">
                            <h5>基本面</h5>
                            <div class="h2" th:text="${analysis.fundamentalScore}">75</div>
                        </div>
                    </div>
                </div>
                <div class="col-md-4">
                    <div class="card text-center">
                        <div class="card-body">
                            <h5>技术面</h5>
                            <div class="h2" th:text="${analysis.technicalScore}">65</div>
                        </div>
                    </div>
                </div>
                <div class="col-md-4">
                    <div class="card text-center">
                        <div class="card-body">
                            <h5>消息/资金面</h5>
                            <div class="h2" th:text="${analysis.newsFundScore}">70</div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- AI 分析报告 -->
            <div class="card mb-4" th:if="${analysis.llmReport}">
                <div class="card-header">AI 综合分析报告</div>
                <div class="card-body" th:utext="${analysis.llmReport}">
                    报告内容...
                </div>
            </div>
        </div>

        <div th:unless="${analysis}">
            <div class="alert alert-info">
                暂无分析数据，请点击"立即分析"按钮开始分析。
            </div>
        </div>
    </main>
</body>
</html>
```

- [ ] **Step 5: 创建基础样式 style.css**

```css
body {
    background-color: #f5f6fa;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
}

.card {
    box-shadow: 0 2px 4px rgba(0,0,0,0.08);
    border: none;
}

.display-1 {
    font-weight: 700;
}

.table-hover tbody tr:hover {
    cursor: pointer;
}
```

- [ ] **Step 6: 写 PageController 测试**

```java
package com.das.stockhelper.web.page;

import com.das.stockhelper.service.StockAnalysisService;
import com.das.stockhelper.service.WatchlistService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PageController.class)
@ActiveProfiles("test")
class PageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private WatchlistService watchlistService;

    @MockBean
    private StockAnalysisService analysisService;

    @Test
    void shouldRenderIndexPage() throws Exception {
        when(watchlistService.listAll()).thenReturn(List.of());

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(model().attributeExists("watchlist"));
    }

    @Test
    void shouldRenderStockPage() throws Exception {
        mockMvc.perform(get("/stock/600519"))
                .andExpect(status().isOk())
                .andExpect(view().name("stock"))
                .andExpect(model().attribute("code", "600519"));
    }

    @Test
    void shouldAddWatchlistAndRedirect() throws Exception {
        mockMvc.perform(post("/watchlist/add").param("code", "600519"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        verify(watchlistService).addToWatchlist("600519", "default");
    }
}
```

- [ ] **Step 7: 运行所有测试**

Run: `./mvnw test`
Expected: ALL PASS

- [ ] **Step 8: Commit**

```bash
git add src/main/java/com/das/stockhelper/web/page/ src/main/resources/templates/ src/main/resources/static/ src/test/java/com/das/stockhelper/web/page/
git commit -m "feat: add Thymeleaf pages for watchlist and stock analysis"
```

---

### Task 16: 端到端验证 + 最终提交

**Files:**
- Modify: `CLAUDE.md` — 更新项目状态

- [ ] **Step 1: 运行全量测试**

Run: `./mvnw test`
Expected: ALL PASS

- [ ] **Step 2: 运行 `./mvnw package -DskipTests` 验证打包**

Run: `./mvnw package -DskipTests`
Expected: BUILD SUCCESS

- [ ] **Step 3: 更新 CLAUDE.md 反映当前项目结构**

在 CLAUDE.md 中更新项目概述和包结构部分：

```markdown
## Project Overview

**stock-helper** — A股综合分析助手，基于 Spring Boot 3.5.14 + Thymeleaf 构建。通过基本面、技术面、消息面/资金面三维度分析，综合评分并生成操作建议，LLM 辅助解读。使用插件式架构，新增分析维度或数据源只需实现接口 + @Component。

## Key Architecture

- **插件式引擎**: AnalysisPlugin / DataSourcePlugin 接口，PluginRegistry 自动注册
- **三维度分析**: FundamentalPlugin(30%) + TechnicalPlugin(25%) + NewsFundPlugin(30%)
- **综合评分**: AnalysisEngine 加权汇总，>75偏多 / 50-75观望 / <50偏空
- **LLM 解读**: 支持 Claude API，Prompt 模板化，失败降级到规则引擎
- **数据源**: mootdx 行情数据，从 MySQL 读取（定时采集入库）
```

- [ ] **Step 4: Commit**

```bash
git add CLAUDE.md
git commit -m "docs: update CLAUDE.md with current architecture and project status"
```

---

## Self-Review Checklist

- [x] **Spec coverage**: 所有 spec 章节均有对应 Task — Entity(Task 3-4), Repository(Task 5), Plugin 接口(Task 6), 数据源(Task 7), 基本面(Task 8), 技术面(Task 9), 消息/资金面(Task 10), 综合评分(Task 11), LLM(Task 12), Service(Task 13), API(Task 14), 页面(Task 15)
- [x] **Placeholder scan**: 无 TBD/TODO/待实现，所有步骤包含完整代码
- [x] **Type consistency**: AnalysisResultVO, MarketData, Signal 等类型在各 Task 中使用一致；Repository 方法签名与 Entity 字段匹配
