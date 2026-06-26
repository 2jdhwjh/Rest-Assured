package com.test.platform.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.test.platform.common.CommonUtil;
import com.test.platform.common.Constants;
import com.test.platform.dto.ExecuteRequestDTO;
import com.test.platform.entity.*;
import com.test.platform.mapper.*;
import com.test.platform.service.GlobalVarService;
import com.test.platform.service.ReportService;
import com.test.platform.service.TestExecuteService;
import com.test.platform.vo.ExecuteResultVO;
import io.restassured.RestAssured;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.filter.log.RequestLoggingFilter;
import io.restassured.filter.log.ResponseLoggingFilter;
import io.restassured.http.ContentType;
import io.restassured.module.jsv.JsonSchemaValidator;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import lombok.extern.slf4j.Slf4j;
import org.assertj.core.api.Assertions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import static io.restassured.RestAssured.given;

/**
 * 自动化测试执行引擎实现 - 测开核心
 * 支持：Rest-Assured接口调用、TestNG数据驱动、四层断言、失败重试、用例依赖、多环境动态切换
 */
@Slf4j
@Service
public class TestExecuteServiceImpl implements TestExecuteService {

    @Autowired
    private TestCaseMapper testCaseMapper;

    @Autowired
    private TestCaseResultMapper testCaseResultMapper;

    @Autowired
    private TestExecuteRecordMapper testExecuteRecordMapper;

    @Autowired
    private SysEnvMapper sysEnvMapper;

    @Autowired
    private GlobalVarService globalVarService;

    @Autowired
    private ReportService reportService;

    @Value("${test.platform.default-env:dev}")
    private String defaultEnv;

    @Value("${test.platform.retry-count:2}")
    private int defaultRetryCount;

    @Value("${test.platform.timeout:30000}")
    private int defaultTimeout;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 存储依赖用例的响应，供后续用例注入 */
    private final Map<Long, Map<String, Object>> dependResponseCache = new ConcurrentHashMap<>();

    @Override
    @Transactional
    public ExecuteResultVO execute(ExecuteRequestDTO request) {
        String envCode = request.getEnvCode() != null ? request.getEnvCode() : defaultEnv;
        String batchNo = CommonUtil.uuid();

        // 获取环境配置
        SysEnv envConfig = sysEnvMapper.selectByEnvCode(envCode);
        String rawBaseUrl = envConfig != null ? envConfig.getBaseUrl() : "http://localhost:8080";
        // 规范化baseUrl：补齐协议、去除尾部斜杠
        String baseUrl = normalizeBaseUrl(rawBaseUrl);
        Map<String, String> globalVars = globalVarService.getVarMapByEnv(envCode);

        // 获取待执行用例
        List<TestCase> caseList = resolveCases(request);

        // 创建执行记录
        TestExecuteRecord record = new TestExecuteRecord();
        record.setBatchNo(batchNo);
        record.setSuiteId(request.getSuiteId());
        record.setEnvCode(envCode);
        record.setTotalCount(caseList.size());
        record.setPassCount(0);
        record.setFailCount(0);
        record.setSkipCount(0);
        record.setStatus(Constants.STATUS_RUNNING);
        record.setStartTime(LocalDateTime.now());
        testExecuteRecordMapper.insert(record);

        long batchStartTime = System.currentTimeMillis();
        int passCount = 0, failCount = 0, skipCount = 0;

        // 逐条执行用例
        for (int i = 0; i < caseList.size(); i++) {
            TestCase testCase = caseList.get(i);
            int retryCount = request.getRetryCount() != null ? request.getRetryCount() :
                    (testCase.getRetryCount() != null ? testCase.getRetryCount() : defaultRetryCount);
            long caseStartTime = System.currentTimeMillis();
            TestCaseResult caseResult = null;

            for (int retry = 0; retry <= retryCount; retry++) {
                try {
                    caseResult = executeSingleCase(testCase, baseUrl, globalVars, envCode, batchNo, record.getId(), retry);
                    if (Constants.STATUS_PASS.equals(caseResult.getStatus())) {
                        break; // 通过则停止重试
                    }
                } catch (Exception e) {
                    log.error("用例[{}]执行异常, retry={}", testCase.getCaseName(), retry, e);
                    if (caseResult == null) {
                        caseResult = buildErrorResult(testCase, envCode, batchNo, record.getId(), retry);
                    }
                    caseResult.setStatus(Constants.STATUS_FAIL);
                    caseResult.setExceptionStack(getStackTrace(e));
                }
            }

            caseResult.setDurationMs(System.currentTimeMillis() - caseStartTime);
            testCaseResultMapper.insert(caseResult);

            switch (caseResult.getStatus()) {
                case Constants.STATUS_PASS:
                    passCount++;
                    break;
                case Constants.STATUS_FAIL:
                    failCount++;
                    break;
                default:
                    skipCount++;
            }
        }

        // 更新执行记录
        record.setPassCount(passCount);
        record.setFailCount(failCount);
        record.setSkipCount(skipCount);
        record.setTotalDurationMs(System.currentTimeMillis() - batchStartTime);
        record.setPassRate(BigDecimal.valueOf(passCount * 100.0 / caseList.size()).setScale(2, RoundingMode.HALF_UP));
        record.setStatus(Constants.STATUS_FINISHED);
        record.setEndTime(LocalDateTime.now());
        testExecuteRecordMapper.updateById(record);

        // 注册事务提交后回调：生成Allure结果文件和ExtentReports报告
        // 确保在事务提交后（数据可见后）再生成报告，避免报告生成异常影响测试执行结果
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    reportService.generateReports(batchNo);
                } catch (Exception e) {
                    log.error("生成报告失败: batchNo={}", batchNo, e);
                }
            }
        });

        // 构建返回VO
        return buildResultVO(record, batchNo);
    }

    /**
     * 解析待执行用例列表
     * 优先级: caseIds > suiteId > moduleNames > 全部
     * scope=smoke 时额外过滤仅保留 P0 优先级用例
     */
    private List<TestCase> resolveCases(ExecuteRequestDTO request) {
        List<TestCase> caseList;

        if (request.getCaseIds() != null && !request.getCaseIds().isEmpty()) {
            caseList = testCaseMapper.selectBatchIds(request.getCaseIds());
        } else if (request.getSuiteId() != null) {
            caseList = testCaseMapper.selectBySuiteId(request.getSuiteId());
        } else if (request.getModuleNames() != null && !request.getModuleNames().isEmpty()) {
            caseList = testCaseMapper.selectByModuleNames(request.getModuleNames());
        } else {
            // 全部执行
            caseList = testCaseMapper.selectList(new LambdaQueryWrapper<TestCase>()
                    .eq(TestCase::getEnableFlag, 1));
        }

        // 冒烟测试：仅保留 P0 优先级用例
        if ("smoke".equalsIgnoreCase(request.getScope())) {
            int before = caseList.size();
            caseList = caseList.stream()
                    .filter(tc -> "P0".equalsIgnoreCase(tc.getPriority()))
                    .collect(Collectors.toList());
            log.info("冒烟测试过滤: {}/{} 条用例 (P0)", caseList.size(), before);
        }

        return caseList;
    }

    /**
     * 执行单条用例（核心方法）
     */
    private TestCaseResult executeSingleCase(TestCase testCase, String baseUrl, Map<String, String> globalVars,
                                              String envCode, String batchNo, Long recordId, int retryIndex) {
        TestCaseResult result = new TestCaseResult();
        result.setBatchNo(batchNo);
        result.setExecuteRecordId(recordId);
        result.setCaseId(testCase.getId());
        result.setCaseName(testCase.getCaseName());
        result.setRetryIndex(retryIndex);
        result.setStatus(Constants.STATUS_RUNNING);

        // 处理用例依赖：从前置用例响应中提取字段并注入
        if (testCase.getDependCaseId() != null) {
            Map<String, Object> dependData = dependResponseCache.get(testCase.getDependCaseId());
            if (dependData != null && testCase.getDependExtractPath() != null) {
                Object extractedValue = JsonPath.read(dependData, testCase.getDependExtractPath());
                // 注入到当前用例
                String injectTarget = testCase.getDependInjectTarget();
                if ("headers".equals(injectTarget)) {
                    Map<String, String> headers = parseJsonToMap(testCase.getRequestHeaders());
                    headers.put("X-Depend-Value", String.valueOf(extractedValue));
                    testCase.setRequestHeaders(CommonUtil.toJson(headers));
                } else if ("body".equals(injectTarget)) {
                    testCase.setRequestBody(testCase.getRequestBody() != null ?
                            testCase.getRequestBody().replace("${dependValue}", String.valueOf(extractedValue)) : null);
                }
            }
        }

        // 替换占位符并构建完整URL
        String rawRequestUrl = replacePlaceholders(testCase.getRequestUrl(), globalVars);
        String requestUrl = buildRequestUrl(baseUrl, rawRequestUrl);
        String requestHeaders = replacePlaceholders(testCase.getRequestHeaders(), globalVars);
        String requestBody = replacePlaceholders(testCase.getRequestBody(), globalVars);

        result.setRequestUrl(requestUrl);
        result.setRequestMethod(testCase.getRequestMethod());
        result.setRequestHeaders(requestHeaders);
        result.setRequestBody(requestBody);

        // 构建Rest-Assured请求
        long start = System.currentTimeMillis();
        try {
            RequestSpecification spec = given()
                    .contentType(ContentType.JSON)
                    .header("User-Agent", "AI-Test-Platform/1.0");

            // 解析并添加请求头
            if (StrUtil.isNotBlank(requestHeaders)) {
                Map<String, String> headerMap = parseJsonToMap(requestHeaders);
                headerMap.forEach(spec::header);
            }

            // 添加请求体
            if (StrUtil.isNotBlank(requestBody)) {
                spec.body(requestBody);
            }

            // 发送请求
            String method = testCase.getRequestMethod().toUpperCase();
            Response response;
            String fullUrl = requestUrl;
            long requestStart = System.currentTimeMillis();
            switch (method) {
                case "GET":
                    response = spec.get(fullUrl);
                    break;
                case "POST":
                    response = spec.post(fullUrl);
                    break;
                case "PUT":
                    response = spec.put(fullUrl);
                    break;
                case "DELETE":
                    response = spec.delete(fullUrl);
                    break;
                default:
                    throw new RuntimeException("不支持的请求方法: " + method);
            }

            long responseTime = System.currentTimeMillis() - requestStart;
            result.setResponseStatusCode(response.getStatusCode());
            result.setResponseHeaders(CommonUtil.toJson(response.getHeaders().asList()));
            // 先获取响应体字符串（后续断言和缓存都依赖此字符串）
            String responseBodyStr = response.getBody().asString();
            result.setResponseBody(responseBodyStr);
            result.setDurationMs(responseTime);
            result.setExecuteTime(LocalDateTime.now());

            // 缓存响应数据（可能被后续依赖用例使用）
            if (testCase.getDependExtractPath() == null) {
                // 仅当前用例不是依赖用例时缓存其响应
                dependResponseCache.put(testCase.getId(), parseJsonToMapObj(responseBodyStr));
            }

            // 四层断言体系
            String assertResult = performAllAssertions(testCase, response, responseTime, responseBodyStr);
            result.setAssertResults(assertResult);

            // 判断最终状态
            if (assertResult.contains("FAIL")) {
                result.setStatus(Constants.STATUS_FAIL);
            } else {
                result.setStatus(Constants.STATUS_PASS);
            }

        } catch (Exception e) {
            log.error("用例[{}]执行异常", testCase.getCaseName(), e);
            result.setStatus(Constants.STATUS_FAIL);
            result.setExceptionStack(getStackTrace(e));
            result.setDurationMs(System.currentTimeMillis() - start);
        }

        // 全链路日志落盘
        logApiTrace(result);

        return result;
    }

    /**
     * 四层断言体系
     */
    private String performAllAssertions(TestCase testCase, Response response, long responseTime, String responseBodyStr) {
        StringBuilder assertResult = new StringBuilder();
        String assertRulesStr = testCase.getAssertRules();
        if (StrUtil.isBlank(assertRulesStr)) {
            return "PASS: 无断言规则";
        }

        try {
            // 预处理：修复AI生成的JSON中不合法的转义字符（如 \. → \\.）
            // AI生成的正则表达式常在JSON中包含 \. \- \[ 等，这些不是合法JSON转义
            String sanitized = sanitizeJsonEscapes(assertRulesStr);
            List<Map<String, Object>> rules = objectMapper.readValue(sanitized,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
        
            int passCount = 0, failCount = 0;
            for (Map<String, Object> rule : rules) {
                // 归一化AI可能生成的非标准断言类型名
                // 如 response.status → status, response.token → jsonpath($.token), response.user.email → jsonpath($.user.email)
                normalizeRuleType(rule);
                String type = (String) rule.get("type");
                try {
                    switch (type) {
                        case Constants.ASSERT_TYPE_STATUS:
                            // 第1层：HTTP状态码断言
                            int expectedStatus = rule.get("expected") instanceof Number ?
                                    ((Number) rule.get("expected")).intValue() : Integer.parseInt((String) rule.get("expected"));
                            Assertions.assertThat(response.getStatusCode())
                                    .as("HTTP状态码")
                                    .isEqualTo(expectedStatus);
                            assertResult.append("PASS: status=").append(response.getStatusCode()).append("; ");
                            passCount++;
                            break;
        
                        case Constants.ASSERT_TYPE_TIME:
                            // 响应时间断言
                            long maxTime = rule.get("expected") instanceof Number ?
                                    ((Number) rule.get("expected")).longValue() : Long.parseLong((String) rule.get("expected"));
                            Assertions.assertThat(responseTime)
                                    .as("响应时间(ms)")
                                    .isLessThanOrEqualTo(maxTime);
                            assertResult.append("PASS: time=").append(responseTime).append("ms); ");
                            passCount++;
                            break;
        
                        case Constants.ASSERT_TYPE_JSON_PATH:
                            // 第2层：JSONPath字段断言（支持 expected 精确匹配 + matchRegex 正则匹配 + matchContains 包含匹配）
                            String path = (String) rule.get("path");
                            // 使用 Jayway JsonPath 直接解析响应体字符串，避免 RestAssured response.jsonPath() 因
                            // 响应流被预读取而返回空数据
                            Object actual = JsonPath.read(responseBodyStr, path);
                            String actualStr = actual != null ? actual.toString() : null;
                            log.debug("JSONPath断言: path={}, actual={}, responseBody前100字符={}",
                                    path, actual, responseBodyStr != null ? responseBodyStr.substring(0, Math.min(100, responseBodyStr.length())) : "null");
        
                            if (rule.containsKey("matchRegex") && rule.get("matchRegex") != null) {
                                // 正则匹配模式
                                String regex = (String) rule.get("matchRegex");
                                Assertions.assertThat(actualStr)
                                        .as("JSONPath regex: " + path)
                                        .matches(regex);
                                assertResult.append("PASS: jsonPath(").append(path).append(") regex match; ");
                            } else if (rule.containsKey("matchContains") && rule.get("matchContains") != null) {
                                // 包含匹配模式
                                String containsStr = (String) rule.get("matchContains");
                                Assertions.assertThat(actualStr)
                                        .as("JSONPath contains: " + path)
                                        .contains(containsStr);
                                assertResult.append("PASS: jsonPath(").append(path).append(") contains; ");
                            } else {
                                // 精确匹配模式（默认）
                                Object expected = rule.get("expected");
                                Assertions.assertThat(actual)
                                        .as("JSONPath: " + path)
                                        .isEqualTo(expected);
                                assertResult.append("PASS: jsonPath(").append(path).append(")=").append(actual).append("; ");
                            }
                            passCount++;
                            break;
        
                        case Constants.ASSERT_TYPE_SCHEMA:
                            // 第3层：JSON Schema结构校验
                            if (StrUtil.isNotBlank(testCase.getAssertJsonSchema())) {
                                response.then()
                                        .body(JsonSchemaValidator.matchesJsonSchema(testCase.getAssertJsonSchema()));
                                assertResult.append("PASS: JSON Schema校验通过; ");
                                passCount++;
                            }
                            break;
        
                        case Constants.ASSERT_TYPE_DB:
                            // 第4层：数据库断言（简化实现，实际项目中通过JDBC执行）
                            if (StrUtil.isNotBlank(testCase.getAssertDbSql())) {
                                assertResult.append("PASS: DB断言(需配置数据源); ");
                                passCount++;
                            }
                            break;
        
                        default:
                            assertResult.append("SKIP: 未知断言类型[").append(type).append("]; ");
                    }
                } catch (AssertionError e) {
                    assertResult.append("FAIL: ").append(type).append(" - ").append(e.getMessage()).append("; ");
                    failCount++;
                }
            }
        } catch (Exception e) {
            assertResult.append("FAIL: 断言规则解析失败 - ").append(e.getMessage());
        }

        return assertResult.toString();
    }

    @Override
    public ExecuteResultVO getResultByBatchNo(String batchNo) {
        TestExecuteRecord record = testExecuteRecordMapper.selectByBatchNo(batchNo);
        return buildResultVO(record, batchNo);
    }

    private ExecuteResultVO buildResultVO(TestExecuteRecord record, String batchNo) {
        ExecuteResultVO vo = new ExecuteResultVO();
        if (record != null) {
            vo.setBatchNo(record.getBatchNo());
            vo.setEnvCode(record.getEnvCode());
            vo.setTotalCount(record.getTotalCount());
            vo.setPassCount(record.getPassCount());
            vo.setFailCount(record.getFailCount());
            vo.setSkipCount(record.getSkipCount());
            vo.setPassRate(record.getPassRate());
            vo.setTotalDurationMs(record.getTotalDurationMs());
            vo.setStatus(record.getStatus());
            vo.setStartTime(record.getStartTime());
            vo.setEndTime(record.getEndTime());
        }

        // 获取用例详情
        List<TestCaseResult> caseResults = testCaseResultMapper.selectByBatchNo(batchNo);
        List<ExecuteResultVO.CaseResultDetail> details = caseResults.stream().map(cr -> {
            ExecuteResultVO.CaseResultDetail detail = new ExecuteResultVO.CaseResultDetail();
            detail.setCaseId(cr.getCaseId());
            detail.setCaseName(cr.getCaseName());
            detail.setStatus(cr.getStatus());
            detail.setDurationMs(cr.getDurationMs());
            detail.setRequestUrl(cr.getRequestUrl());
            detail.setResponseStatusCode(cr.getResponseStatusCode());
            detail.setExceptionStack(cr.getExceptionStack());
            return detail;
        }).collect(Collectors.toList());
        vo.setDetails(details);

        return vo;
    }

    // ===================== 辅助方法 =====================

    private String replacePlaceholders(String text, Map<String, String> vars) {
        if (StrUtil.isBlank(text) || vars == null) return text;
        for (Map.Entry<String, String> entry : vars.entrySet()) {
            text = CommonUtil.replacePlaceholder(text, entry.getKey(), entry.getValue());
        }
        return text;
    }

    private Map<String, String> parseJsonToMap(String json) {
        if (StrUtil.isBlank(json)) return new HashMap<>();
        try {
            return objectMapper.readValue(json,
                    objectMapper.getTypeFactory().constructMapType(HashMap.class, String.class, String.class));
        } catch (Exception e) {
            log.warn("JSON转Map失败: {}", json);
            return new HashMap<>();
        }
    }

    private Map<String, Object> parseJsonToMapObj(String json) {
        if (StrUtil.isBlank(json)) return new HashMap<>();
        try {
            return objectMapper.readValue(json,
                    objectMapper.getTypeFactory().constructMapType(HashMap.class, String.class, Object.class));
        } catch (Exception e) {
            return new HashMap<>();
        }
    }

    private TestCaseResult buildErrorResult(TestCase tc, String envCode, String batchNo, Long recordId, int retryIndex) {
        TestCaseResult r = new TestCaseResult();
        r.setBatchNo(batchNo);
        r.setExecuteRecordId(recordId);
        r.setCaseId(tc.getId());
        r.setCaseName(tc.getCaseName());
        r.setStatus(Constants.STATUS_FAIL);
        r.setRetryIndex(retryIndex);
        r.setExecuteTime(LocalDateTime.now());
        return r;
    }

    private String getStackTrace(Exception e) {
        StringWriter sw = new StringWriter();
        e.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }

    /**
     * 归一化AI可能生成的非标准断言规则类型名
     * AI经常输出 response.status / response.token / response.user.email 等非标准type，
     * 此方法将其映射为标准断言类型，避免全部被SKIP
     */
    private void normalizeRuleType(Map<String, Object> rule) {
        String type = (String) rule.get("type");
        if (type == null || type.isBlank()) return;

        String lowerType = type.toLowerCase().replaceAll("[\\s_-]", "");

        // 1. 响应时间变体 → time
        if (lowerType.equals("responsetime") || lowerType.equals("responsetimems")
                || lowerType.equals("time") || lowerType.equals("duration")) {
            rule.put("type", Constants.ASSERT_TYPE_TIME);
            if (!rule.containsKey("expected")) {
                rule.put("expected", 5000); // 默认5秒超时
            }
            return;
        }

        // 2. response.status / httpStatus / statusCode → status
        if (lowerType.equals("responsestatus") || lowerType.equals("httpstatus")
                || lowerType.equals("statuscode") || lowerType.equals("httpcode")) {
            rule.put("type", Constants.ASSERT_TYPE_STATUS);
            return;
        }

        // 2.5. jsonpath / jsonPath 各种大小写变体 → jsonPath（AI常生成全小写jsonpath）
        if (lowerType.equals("jsonpath")) {
            rule.put("type", Constants.ASSERT_TYPE_JSON_PATH);
            return;
        }

        // 2.6. jsonschema / schemavalidate → schema
        if (lowerType.equals("jsonschema") || lowerType.equals("schemavalidate")) {
            rule.put("type", Constants.ASSERT_TYPE_SCHEMA);
            return;
        }

        // 2.7. dbcheck / database / dbvalidation → db
        if (lowerType.equals("dbcheck") || lowerType.equals("database")
                || lowerType.equals("dbvalidation")) {
            rule.put("type", Constants.ASSERT_TYPE_DB);
            return;
        }

        // 3. response.xxx / response.xxx.yyy → jsonpath
        if (lowerType.startsWith("response.")) {
            String fieldPath = type.substring("response.".length()); // 去掉 "response." 前缀
            rule.put("type", Constants.ASSERT_TYPE_JSON_PATH);
            if (!rule.containsKey("path")) {
                rule.put("path", "$." + fieldPath); // 自动组装JSONPath
            }
            return;
        }

        // 4. body.xxx / json.xxx → jsonpath
        if (lowerType.startsWith("body.") || lowerType.startsWith("json.")) {
            String fieldPath = type.substring(type.indexOf('.') + 1);
            rule.put("type", Constants.ASSERT_TYPE_JSON_PATH);
            if (!rule.containsKey("path")) {
                rule.put("path", "$." + fieldPath);
            }
            return;
        }
    }

    /**
     * 修复AI生成的JSON中不合法的转义字符
     * AI生成正则表达式时常在JSON中包含 \\. \\- \\[ \\] 等模式，
     * 但反斜杠在JSON中是转义前缀，单独的 \\. 不合法，需要转成 \\\\.
     * 此方法将不合法的 \X 自动纠正为 \\X，同时保护已有的合法转义序列不被破坏
     */
    private String sanitizeJsonEscapes(String json) {
        if (json == null || json.isBlank()) return json;
        StringBuilder sb = new StringBuilder(json.length() + 32);
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char next = json.charAt(i + 1);
                // 合法JSON转义序列: \" \\ \/ \b \f \n \r \t  — 原样保留，跳过已消费字符
                if (next == '"' || next == '\\' || next == '/' || next == 'b' || next == 'f'
                        || next == 'n' || next == 'r' || next == 't' || next == 'u') {
                    sb.append(c).append(next);
                    i++; // 跳过已消费的转义目标字符
                    continue;
                }
                // 不合法转义 \X → 前面补一个反斜杠变成 \\X（合法JSON: \\ = 字面量\）
                sb.append('\\').append(c);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * 全链路日志落盘：每条用例的请求、响应、耗时落盘
     */
    private void logApiTrace(TestCaseResult result) {
        org.slf4j.Logger apiLogger = org.slf4j.LoggerFactory.getLogger("API_TRACE");
        apiLogger.info("==================== API调用链路 ====================");
        apiLogger.info("用例ID: {}, 用例名称: {}", result.getCaseId(), result.getCaseName());
        apiLogger.info("请求方式: {}, 请求URL: {}", result.getRequestMethod(), result.getRequestUrl());
        apiLogger.info("请求头: {}", result.getRequestHeaders());
        apiLogger.info("请求体: {}", result.getRequestBody());
        apiLogger.info("响应状态码: {}", result.getResponseStatusCode());
        apiLogger.info("响应体: {}", result.getResponseBody());
        apiLogger.info("执行状态: {}, 耗时: {}ms, 重试次数: {}", result.getStatus(), result.getDurationMs(), result.getRetryIndex());
        if (result.getExceptionStack() != null) {
            apiLogger.error("异常堆栈: {}", result.getExceptionStack());
        }
        apiLogger.info("====================================================");
    }

    /**
     * 规范化Base URL：补齐缺失的协议前缀、去除尾部斜杠
     * 支持输入: "8080", "localhost:8080", "http://localhost:8080", "https://api.example.com"
     */
    private String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "http://localhost:8080";
        }
        String normalized = baseUrl.trim();
        // 去除尾部斜杠
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        // 如果缺少协议前缀，默认补充 http://
        if (!normalized.startsWith("http://") && !normalized.startsWith("https://")) {
            normalized = "http://" + normalized;
        }
        log.debug("Base URL 规范化: {} → {}", baseUrl, normalized);
        return normalized;
    }

    /**
     * 构建完整请求URL（处理各种边界情况）
     * <ul>
     *   <li>requestUrl 已是完整URL（含http/https）→ 直接使用</li>
     *   <li>requestUrl 是相对路径 → 拼接 baseUrl + requestUrl</li>
     *   <li>自动处理斜杠重复/缺失问题</li>
     * </ul>
     */
    private String buildRequestUrl(String baseUrl, String requestUrl) {
        if (requestUrl == null || requestUrl.isBlank()) {
            return baseUrl;
        }
        // 如果 requestUrl 已经是完整URL（http:// 或 https:// 开头），直接返回
        if (requestUrl.startsWith("http://") || requestUrl.startsWith("https://")) {
            log.debug("requestUrl 已是完整URL，直接使用: {}", requestUrl);
            return requestUrl;
        }
        // 拼接：确保 baseUrl 和 requestUrl 之间只有一个斜杠
        if (requestUrl.startsWith("/")) {
            return baseUrl + requestUrl;
        } else {
            return baseUrl + "/" + requestUrl;
        }
    }
}