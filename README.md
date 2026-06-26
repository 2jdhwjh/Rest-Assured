# AI Test Platform — 企业级 AI 测试平台

## 项目简介

AI Test Platform 是一个**企业级 AI 驱动的 API 自动化测试平台**，覆盖主流测开核心技术栈。平台通过集成大语言模型（豆包），实现测试用例的智能生成、自动执行、结果评估和可视化报告输出，大幅提升测试效率和质量。

### 核心能力

| 能力模块 | 技术实现 | 说明 |
|---------|---------|------|
| **AI 用例生成** | 豆包大模型（火山引擎方舟） | 根据接口文档自动生成多场景测试用例，支持 RAG 增强 |
| **多文件导入** | 混合解析策略 | 支持 OpenAPI/Swagger、Postman、Excel、HAR、cURL 等格式 |
| **自动化执行** | Rest-Assured + TestNG | 动态从数据库加载用例，支持失败重试、用例依赖、环境切换 |
| **四层断言** | AssertJ | 状态码 → JSONPath → JSON Schema → 数据库断言 |
| **双报告体系** | Allure + ExtentReports | 自动生成可视化 HTML 报告，含请求/响应详情 |
| **Mock 服务** | WireMock | 内嵌 HTTP Mock 服务，支持规则持久化 |
| **环境管理** | 多环境配置 | dev / test / staging 三套环境，全局变量占位符替换 |

---

## 技术栈

| 类别 | 技术 | 版本 |
|------|------|------|
| 基础框架 | Spring Boot | 3.2.5 |
| JDK | Java | 17 |
| 构建工具 | Maven | 3.9+ |
| ORM | MyBatis-Plus | 3.5.5 |
| 数据库 | MySQL | 8.0 |
| 接口测试引擎 | Rest-Assured | 5.4.0 |
| 测试框架 | TestNG | 7.10.2 |
| 流式断言 | AssertJ | 3.25.3 |
| 可视化报告 | Allure | 2.27.0 |
| HTML 报告 | ExtentReports | 5.1.2 |
| Mock 服务 | WireMock | 3.9.1 |
| 数据处理 | EasyExcel + Hutool | 3.3.2 / 5.8.25 |
| API 文档 | SpringDoc OpenAPI | 2.5.0 |
| 日志 | SLF4J + Logback | — |
| 容器化 | Docker + Docker Compose | — |
| CI/CD | Jenkins Pipeline | — |

---

## 项目结构

```
Rest-Assured/
├── .mvn/
│   └── jvm.config                        # Maven JVM 参数（UTF-8 编码）
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   ├── com/test/platform/
│   │   │   │   ├── TestPlatformApplication.java   # 🚀 Spring Boot 启动类
│   │   │   │   ├── common/                        # 通用模块
│   │   │   │   │   ├── Constants.java             # 全局常量（断言类型、状态、优先级）
│   │   │   │   │   ├── Result.java                # 统一响应封装
│   │   │   │   │   ├── ResultCode.java            # 响应码枚举
│   │   │   │   │   ├── CommonUtil.java            # 工具方法（UUID、JSON、占位符）
│   │   │   │   │   ├── BusinessException.java     # 业务异常
│   │   │   │   │   └── GlobalExceptionHandler.java # 全局异常处理
│   │   │   │   ├── config/                        # 配置模块
│   │   │   │   │   ├── MyBatisPlusConfig.java     # MyBatis-Plus 分页与乐观锁
│   │   │   │   │   ├── OpenApiConfig.java         # SpringDoc OpenAPI 配置
│   │   │   │   │   ├── RestClientConfig.java      # Rest-Assured 全局配置
│   │   │   │   │   └── WebMvcConfig.java          # CORS 跨域配置
│   │   │   │   ├── controller/                    # 控制器层（10个）
│   │   │   │   │   ├── AiController.java          # 🤖 AI 用例生成、文件导入、RAG、评估
│   │   │   │   │   ├── AiModelConfigController.java # AI 模型配置管理
│   │   │   │   │   ├── ApiDocumentController.java # 接口文档管理
│   │   │   │   │   ├── EnvController.java         # 环境配置管理
│   │   │   │   │   ├── GlobalVarController.java   # 全局变量管理
│   │   │   │   │   ├── MockController.java        # Mock 规则管理
│   │   │   │   │   ├── ReportController.java      # 报告查询与统计
│   │   │   │   │   ├── TestCaseController.java    # 测试用例 CRUD
│   │   │   │   │   ├── TestExecuteController.java # 测试执行触发
│   │   │   │   │   └── TestSuiteController.java   # 测试套件管理
│   │   │   │   ├── dto/                           # 数据传输对象
│   │   │   │   │   ├── AiGenerateDTO.java         # AI 生成请求参数
│   │   │   │   │   ├── ExecuteRequestDTO.java     # 执行请求参数
│   │   │   │   │   ├── MockRuleDTO.java           # Mock 规则
│   │   │   │   │   └── TestCaseQueryDTO.java      # 用例查询参数
│   │   │   │   ├── entity/                        # 数据库实体（8个表）
│   │   │   │   │   ├── AiModelConfig.java         # AI 模型配置
│   │   │   │   │   ├── ApiDocument.java           # 接口文档
│   │   │   │   │   ├── SysEnv.java                # 环境配置
│   │   │   │   │   ├── SysGlobalVar.java          # 全局变量
│   │   │   │   │   ├── TestCase.java              # 测试用例
│   │   │   │   │   ├── TestCaseResult.java        # 用例执行详情
│   │   │   │   │   ├── TestExecuteRecord.java     # 执行批次记录
│   │   │   │   │   └── TestSuite.java             # 测试套件
│   │   │   │   ├── engine/                        # 执行引擎
│   │   │   │   │   ├── AllureTestNgListener.java  # Allure + TestNG 监听器
│   │   │   │   │   ├── ExtentReportListener.java  # ExtentReports 报告监听器
│   │   │   │   │   └── RetryAnalyzer.java         # 失败重试分析器
│   │   │   │   ├── mapper/                        # MyBatis-Plus Mapper 接口
│   │   │   │   ├── service/                       # 服务层接口
│   │   │   │   │   ├── AiService.java             # AI 服务 SPI（策略模式）
│   │   │   │   │   ├── AiServiceFactory.java      # AI 服务工厂
│   │   │   │   │   ├── AiRagService.java          # RAG 检索增强服务
│   │   │   │   │   ├── AiEvaluateService.java     # AI 评估服务
│   │   │   │   │   ├── FileParseService.java      # 文件解析服务
│   │   │   │   │   ├── TestExecuteService.java    # 测试执行服务
│   │   │   │   │   ├── ReportService.java         # 报告生成服务
│   │   │   │   │   ├── MockService.java           # Mock 服务
│   │   │   │   │   └── impl/                      # 服务实现类
│   │   │   │   │       ├── DoubaoAiServiceImpl.java       # 🔥 豆包 AI 核心实现（530行）
│   │   │   │   │       ├── TestExecuteServiceImpl.java    # 🔥 测试执行引擎（701行）
│   │   │   │   │       ├── ReportServiceImpl.java         # 🔥 双报告生成（549行）
│   │   │   │   │       ├── FileParseServiceImpl.java      # 多文件解析（487行）
│   │   │   │   │       ├── AiRagServiceImpl.java          # RAG 检索增强
│   │   │   │   │       ├── AiEvaluateServiceImpl.java     # AI 质量评估
│   │   │   │   │       ├── MockServiceImpl.java           # WireMock 实现
│   │   │   │   │       ├── TestCaseServiceImpl.java       # 用例管理
│   │   │   │   │       ├── EnvServiceImpl.java            # 环境管理
│   │   │   │   │       └── GlobalVarServiceImpl.java      # 全局变量管理
│   │   │   │   └── vo/                            # 视图对象
│   │   │   │       ├── AiEvaluateResultVO.java    # AI 评估结果
│   │   │   │       ├── AiGenerateResultVO.java    # AI 生成结果
│   │   │   │       ├── ExecuteResultVO.java       # 执行结果
│   │   │   │       ├── PageVO.java                # 分页结果
│   │   │   │       └── TestCaseVO.java            # 用例视图
│   │   │   ├── Mytest.AiApiTest.java                    # 豆包 API 独立测试类
│   │   │   └── Main.java                         # 算法题（非项目代码）
│   │   └── resources/
│   │       ├── application.yml                   # 主配置文件
│   │       ├── application-dev.yml               # 开发环境配置
│   │       ├── application-test.yml              # 测试环境配置
│   │       ├── application-staging.yml           # 预发布环境配置
│   │       ├── logback-spring.xml                # 日志配置（控制台+文件+错误+API链路）
│   │       ├── db/
│   │       │   └── init.sql                      # 🔥 数据库初始化脚本（8张表 + 种子数据）
│   │       └── static/
│   │           └── index.html                    # 平台前端页面
│   └── test/
│       ├── java/com/test/platform/engine/
│       │   └── TestCaseExecutor.java             # 🔥 TestNG 动态执行器（Spring-aware）
│       └── resources/
│           └── testng.xml                        # TestNG 套件配置（冒烟+全量）
├── allure-results/                               # Allure 报告原始数据
├── data/
│   └── mock-rules.json                           # Mock 规则持久化文件
├── logs/                                         # 应用日志目录
├── target/                                       # Maven 构建输出
├── Dockerfile                                    # Docker 多阶段构建
├── docker-compose.yml                            # Docker Compose 编排
├── Jenkinsfile                                   # Jenkins CI/CD Pipeline
├── pom.xml                                       # Maven 依赖与构建配置
└── .gitignore                                    # Git 忽略规则
```

---

## 数据库设计

项目使用 MySQL 8.0，数据库名为 `ai_test_platform`，共 **8 张核心表**：

### 实体关系图（简化）

```
┌─────────────────┐     ┌─────────────────┐     ┌──────────────────────┐
│  api_document   │────▶│   test_case     │────▶│  test_execute_record │
│  (接口文档)      │     │   (测试用例)     │     │  (执行批次统计)        │
└─────────────────┘     └─────────────────┘     └──────────────────────┘
                                  │                         │
                                  ▼                         ▼
┌─────────────────┐     ┌─────────────────┐     ┌──────────────────────┐
│  test_suite     │     │  sys_global_var │     │  test_case_result    │
│  (测试套件)      │     │  (全局变量)      │     │  (用例执行详情)        │
└─────────────────┘     └─────────────────┘     └──────────────────────┘

┌─────────────────┐     ┌─────────────────┐
│  sys_env        │     │ ai_model_config │
│  (环境配置)      │     │ (AI模型配置)     │
└─────────────────┘     └─────────────────┘
```

### 表说明

| 表名 | 说明 | 核心字段 |
|------|------|---------|
| `api_document` | 接口文档表 | api_name, api_path, request_method, request_body, response_body, module_name |
| `test_case` | 测试用例表 | case_name, case_type, priority, request_url, assert_rules, depend_case_id |
| `test_suite` | 测试套件表 | suite_name, env_code, cron_expression |
| `test_execute_record` | 执行批次统计 | batch_no, pass_count, fail_count, pass_rate, status |
| `test_case_result` | 用例执行详情 | batch_no, case_id, status, response_body, assert_results, duration_ms |
| `ai_model_config` | AI 模型配置 | model_code, api_url, api_key, model_params |
| `sys_env` | 多环境配置 | env_code, base_url, db_host, db_port |
| `sys_global_var` | 全局变量 | var_name, var_value, env_code（按环境隔离） |

---

## 工作流程

### 整体数据流

```
                ┌──────────────┐
                │  上传接口文件  │ (Swagger/Postman/Excel/HAR/cURL...)
                └──────┬───────┘
                       │
                       ▼
              ┌─────────────────┐
              │ FileParseService │ ← 程序化解析 + AI 兜底提取
              └────────┬────────┘
                       │
                       ▼
              ┌─────────────────┐
              │  ApiDocument      │ → 存入数据库
              └────────┬────────┘
                       │
                       ▼
         ┌─────────────────────────────┐
         │   DoubaoAiServiceImpl       │ ← 豆包大模型生成测试用例
         │   · Prompt 场景驱动生成      │
         │   · 基线覆盖 + 补充用例      │
         │   · 字段标准化 + 校验入库    │
         └─────────────┬───────────────┘
                       │
                       ▼
              ┌─────────────────┐
              │   TestCase       │ → 存入数据库（含 assert_rules）
              └────────┬────────┘
                       │
                       ▼
         ┌─────────────────────────────┐
         │   TestCaseExecutor          │ ← TestNG 动态执行器
         │   · 按模块/套件/全量加载用例  │
         │   · 环境 + 全局变量替换      │
         │   · Rest-Assured 发送请求   │
         └─────────────┬───────────────┘
                       │
                       ▼
         ┌─────────────────────────────┐
         │   TestExecuteServiceImpl    │ ← 核心执行引擎
         │   · 四层断言校验             │
         │   · 失败重试                 │
         │   · 用例依赖处理             │
         │   · 全链路日志落盘           │
         └─────────────┬───────────────┘
                       │
                       ▼
         ┌─────────────────────────────┐
         │   ReportServiceImpl         │ ← 事务提交后生成报告
         │   · Allure JSON 结果文件     │
         │   · ExtentReports HTML 报告 │
         │   · 编码修复（GBK→UTF-8）    │
         └─────────────┬───────────────┘
                       │
                       ▼
         ┌─────────────────────────────┐
         │   AiEvaluateService         │ ← AI 语义级质量评估
         │   · 假阳性/假阴性检测        │
         │   · 业务正确性评估           │
         └─────────────────────────────┘
```

### AI 用例生成流程（详细）

```
输入: 接口文档 (ApiDocument)
  │
  ├── 1. Prompt 构建
  │   ├── 场景驱动: 遍历 responseBody 数组逐一映射
  │   ├── 补充覆盖: boundary / auth / dependency / exception
  │   └── 数据来源铁律: 仅使用文档数据，禁止 AI 编造
  │
  ├── 2. 调用豆包 API（OpenAI 兼容接口）
  │   ├── ObjectMapper 安全构建 JSON（禁止手动拼接）
  │   └── 120s 超时，自动重试
  │
  ├── 3. 响应解析
  │   ├── 清理 Markdown 标记
  │   ├── Jackson 反序列化 JSON 数组
  │   └── 逐行解析兜底
  │
  ├── 4. 字段标准化 (normalizeCaseMaps)
  │   └── 47+ 种变体映射（中文键名、snake_case、缩写等）
  │
  ├── 5. 校验 + 去重 + 入库
  │   ├── 必填字段检查（缺少时自动生成 caseName）
  │   ├── 同名去重（支持 overwrite 覆盖模式）
  │   └── 构建 TestCase 实体并写入数据库
  │
  └── 输出: AiGenerateResultVO (生成数/入库数/失败数/跳过数)
```

### 测试执行流程（详细）

```
输入: ExecuteRequestDTO (envCode, moduleNames, scope, retryCount)
  │
  ├── 1. 解析待执行用例
  │   ├── caseIds > suiteId > moduleNames > 全部
  │   └── scope=smoke 时过滤仅保留 P0 用例
  │
  ├── 2. 环境配置加载
  │   ├── SysEnv: baseUrl + 数据库配置
  │   └── GlobalVar: 占位符 ${varName} → 环境对应值
  │
  ├── 3. 逐条执行 (支持失败重试)
  │   ├── 3.1 依赖处理: 从前置用例提取字段并注入
  │   ├── 3.2 占位符替换: ${token} → Bearer xxx
  │   ├── 3.3 Rest-Assured 构建请求 (GET/POST/PUT/DELETE)
  │   ├── 3.4 发送请求并获取响应
  │   └── 3.5 四层断言校验
  │       ├── Layer 1: HTTP 状态码断言 (status)
  │       ├── Layer 2: JSONPath 字段断言 (jsonPath)
  │       │   └── 支持: expected 精确 / matchRegex 正则 / matchContains 包含
  │       ├── Layer 3: JSON Schema 结构校验 (schema)
  │       └── Layer 4: 数据库断言 (db)
  │
  ├── 4. 结果持久化
  │   ├── test_execute_record: 批次统计
  │   └── test_case_result: 每条用例详情（请求/响应/断言/异常）
  │
  ├── 5. 事务提交后 → 报告生成
  │   ├── Allure: 生成 -result.json 和 -container.json 文件
  │   └── ExtentReports: 生成 HTML 可视化报告（自动修复 GBK 编码）
  │
  └── 输出: ExecuteResultVO (batchNo, passCount, failCount, passRate)
```

---

## 核心设计亮点

### 1. 四层递进式断言体系

```
HTTP 状态码 → JSONPath 字段 → JSON Schema 结构 → 数据库一致性
     ↓              ↓                ↓               ↓
   status         jsonPath         schema            db
  200/400/500   $.code=0      结构校验        COUNT(*) 期望值
```

### 2. AI 断言类型归一化

AI 生成的 `assertRules.type` 常常不规范（如 `response.status`、`responsetime`、小写 `jsonpath`），系统自动将 **17+ 种变体** 归一化为标准类型：

```
response.status / httpStatus / statusCode  →  status
response.xxx.yyy / body.xxx / json.xxx     →  jsonPath (自动补 $. 前缀)
responsetime / duration                     →  time
jsonschema / schemavalidate                →  schema
dbcheck / database / dbvalidation         →  db
```

### 3. JSON 转义自动修复

AI 生成正则表达式时常包含不合法的 JSON 转义（如 `\.` `\-` `\[`），执行引擎在断言解析前自动修复这些不合规转义，同时保护合法的 `\n` `\"` `\t` 等序列不被破坏。

### 4. 用例字段名标准化（47+ 种变体）

AI 可能返回中文键名、snake_case、缩写等多种变体，系统自动映射为统一标准键名：

```
用例名称 / case_name / name / title         →  caseName
请求方式 / http_method / method              →  requestMethod
请求路径 / url / path / api_path            →  requestUrl
断言规则 / assertions / checks              →  assertRules
```

### 5. 报告编码兜底修复

ExtentReports 在 Windows 环境下使用 `FileWriter`（系统默认 GBK 编码）写入 HTML，但模板声明 `UTF-8`，导致浏览器显示中文乱码。系统在报告写入后自动检测乱码特征（`\ufffd`）并重新以 UTF-8 编码写入。

### 6. 事务提交后生成报告

报告生成操作注册为 Spring 事务同步回调（`afterCommit`），确保：
- 测试执行数据已完整落库后再生成报告
- 报告生成异常不会回滚测试执行结果

---

## 环境要求

| 依赖 | 版本要求 | 说明 |
|------|---------|------|
| JDK | 17+ | 推荐 Eclipse Temurin / Oracle JDK |
| Maven | 3.9+ | 构建与依赖管理 |
| MySQL | 8.0+ | 数据库，字符集 utf8mb4 |
| Docker（可选） | 20.10+ | 容器化部署 |
| Allure CLI（可选） | 2.27+ | 本地查看 Allure 报告 |

---

## 快速开始

### 1. 克隆项目

```bash
git clone <repository-url>
cd Rest-Assured
```

### 2. 初始化数据库

在 MySQL 中执行初始化脚本：

```bash
# 方式一：MySQL 命令行
mysql -u root -p < src/main/resources/db/init.sql

# 方式二：连接 MySQL 后执行
source src/main/resources/db/init.sql;
```

脚本会自动创建 `ai_test_platform` 数据库、8 张表，并插入种子数据（环境配置、全局变量、AI 模型配置）。

> ⚠️ **重要**：初始化后请根据需要修改数据库中的 AI 模型 `api_key` 和全局变量中的 `token` 值。

### 3. 修改配置

编辑 `src/main/resources/application-dev.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/ai_test_platform?...  # 确认连接信息
    username: root
    password: 123456  # 替换为实际密码
```

### 4. 编译运行

```bash
# Windows PowerShell 环境
mvn clean compile -DskipTests
mvn spring-boot:run
```

服务启动后访问：
- **API 接口文档 (Swagger UI)**：http://localhost:8080/swagger-ui.html
- **平台前端页面**：http://localhost:8080/index.html

---

## 执行测试

### 全量测试（所有模块）

```bash
mvn clean test
```

### 按模块执行（指定模块名）

```bash
mvn clean test "-Dtest.modules=用户认证模块,订单管理模块"
```

### 冒烟测试（仅 P0 优先级）

```bash
mvn clean test "-Dtest.scope=smoke"
```

### 按模块 + 冒烟

```bash
mvn clean test "-Dtest.scope=smoke" "-Dtest.modules=用户认证模块"
```

### 查看 Allure 报告（本地）

```bash
# 安装 Allure CLI 后执行
allure serve target/allure-results

# 或使用 Maven 插件
mvn allure:report
mvn allure:serve
```

### ExtentReports 报告

报告自动生成在 `target/extent-reports/` 目录下，用浏览器打开 `.html` 文件即可。

---

## 核心 REST API

### AI 用例生成

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/ai/generate` | POST | 根据接口文档 ID 生成用例 |
| `/api/ai/import-and-generate` | POST | 上传文件并 AI 生成用例（支持 Swagger/Postman/Excel/HAR 等）|
| `/api/ai/generate-with-rag` | POST | RAG 增强生成（AI 自动决定最优数量）|
| `/api/ai/evaluate/{batchNo}` | POST | AI 语义级评估执行结果 |
| `/api/ai/determine-count` | POST | AI 分析接口并决定最优用例数 |

### 测试执行

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/execute/run` | POST | 触发测试执行 |
| `/api/execute/result/{batchNo}` | GET | 查询批次执行结果 |
| `/api/execute/records` | GET | 执行记录列表 |

### 报告

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/report/records` | GET | 报告记录列表 |
| `/api/report/{batchNo}` | GET | 批次详情 |
| `/api/report/allure-path/{batchNo}` | GET | Allure 结果路径 |
| `/api/report/extent-path/{batchNo}` | GET | ExtentReport 路径 |
| `/api/report/stats` | GET | 全局统计数据 |

### Mock 服务

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/mock/rules` | GET | 查看所有 Mock 规则 |
| `/api/mock/rules` | POST | 添加 Mock 规则 |
| `/api/mock/rules/{id}` | PUT | 更新 Mock 规则 |
| `/api/mock/rules/{id}` | DELETE | 删除 Mock 规则 |

完整 API 文档请访问 Swagger UI：http://localhost:8080/swagger-ui.html

---

## 执行环境切换

平台支持 **三套环境**（dev / test / staging），通过 `sys_env` 表和 `sys_global_var` 表管理：

```
用例中占位符 ${token}  →  查询当前环境对应的变量值  →  替换为实际值后发送请求
```

切换环境：
- API 调用时传入 `envCode` 参数
- 或在 `application.yml` 中修改 `test.platform.default-env`

---

## Docker 部署

### 前置条件

- 本机已安装 MySQL 8.0，并已执行 `init.sql`
- 修改 `docker-compose.yml` 中的数据库密码

### 一键启动

```bash
docker-compose up -d
```

### 查看日志

```bash
docker-compose logs -f app
```

### 停止服务

```bash
docker-compose down
```

### 手动构建镜像

```bash
docker build -t ai-test-platform .
docker run -p 8080:8080 \
  -e SPRING_DATASOURCE_URL="jdbc:mysql://host.docker.internal:3306/ai_test_platform?..." \
  -e SPRING_DATASOURCE_USERNAME=root \
  -e SPRING_DATASOURCE_PASSWORD=123456 \
  ai-test-platform
```

---

## Jenkins CI/CD Pipeline

项目包含完整的 Jenkins Pipeline 脚本（`Jenkinsfile`），支持以下阶段：

```
Checkout → Compile → Test Execute → Allure Report → Extent Report → Package → Archive
```

参数化构建：
- `ENV_CODE`：选择执行环境（dev / test / staging）
- `SKIP_TEST`：是否跳过测试执行

---

## 日志说明

日志输出位置（`logs/` 目录）：

| 文件 | 说明 |
|------|------|
| `ai-test-platform.log` | 全量日志（按天切割，保留 30 天）|
| `api-trace.log` | API 请求/响应全链路日志 |
| `error.log` | 错误日志（仅 ERROR 级别）|

---

## 注意事项

1. **AI 模型配置**：首次运行前需在 `ai_model_config` 表中配置正确的豆包 API Key 和推理接入点 ID
2. **数据库密码**：`init.sql` 和配置文件中使用示例密码 `123456`，生产环境请务必修改
3. **编码**：Windows 环境下 Maven/JVM 已自动配置 UTF-8 编码（`.mvn/jvm.config`）
4. **WireMock 端口**：Mock 服务默认使用 9999 端口，可在配置中修改
5. **文件大小**：上传文件限制 50MB（可在 `application.yml` 中调整）
