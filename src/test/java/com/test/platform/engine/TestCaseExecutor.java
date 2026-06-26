package com.test.platform.engine;

import cn.hutool.core.util.StrUtil;
import com.test.platform.dto.ExecuteRequestDTO;
import com.test.platform.service.TestExecuteService;
import com.test.platform.vo.ExecuteResultVO;
import io.qameta.allure.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.testng.AbstractTestNGSpringContextTests;
import org.testng.Assert;
import jakarta.annotation.PostConstruct;
import org.testng.annotations.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * TestNG 测试执行器 - Spring-aware 动态执行引擎
 * <p>
 * 从数据库读取测试用例并执行，支持通过以下方式指定模块名（对应数据库 module_name 字段）：
 * <ul>
 *   <li>JVM参数: -Dtest.modules=用户认证模块,订单管理模块</li>
 *   <li>环境变量: TEST_MODULES=用户认证模块,订单管理模块</li>
 *   <li>application.yml: test.modules=用户认证模块,订单管理模块</li>
 * </ul>
 * <p>
 * 支持通过以下方式指定执行范围：
 * <ul>
 *   <li>JVM参数: -Dtest.scope=smoke  (仅P0冒烟测试) / -Dtest.scope=full (全量)</li>
 *   <li>环境变量: TEST_SCOPE=smoke</li>
 *   <li>application.yml: test.scope=full</li>
 * </ul>
 * <p>
 * 执行方式示例:
 * <ul>
 *   <li>全量测试: mvn clean test "-Dtest.modules=用户认证模块"</li>
 *   <li>冒烟测试: mvn clean test "-Dtest.scope=smoke" "-Dtest.modules=用户认证模块"</li>
 * </ul>
 */
@Epic("API自动化测试")
@Feature("动态用例执行引擎")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
public class TestCaseExecutor extends AbstractTestNGSpringContextTests {

    private static final Logger log = LoggerFactory.getLogger(TestCaseExecutor.class);

    @Autowired
    private TestExecuteService testExecuteService;

    /** 要执行的模块名列表（逗号分隔），对应数据库 module_name 字段，可通过 -Dtest.modules=用户认证模块,订单管理模块 设置 */
    @Value("${test.modules:}")
    private String moduleNamesConfig;

    /** 执行范围: smoke(仅P0冒烟) / full(全量)，可通过 -Dtest.scope=smoke 设置 */
    @Value("${test.scope:}")
    private String scopeConfig;

    /** 执行环境 */
    @Value("${test.platform.default-env:dev}")
    private String envCode;

    /** 失败重试次数 */
    @Value("${test.platform.retry-count:2}")
    private int retryCount;

    /** 解析后的模块名列表，默认空列表（全部执行），由 @PostConstruct 和 @BeforeMethod 双重保障初始化 */
    private List<String> parsedModuleNames = Collections.emptyList();

    /** 解析后的执行范围，默认 full（全量执行），由 @PostConstruct 和 @BeforeMethod 双重保障初始化 */
    private String resolvedScope = "full";

    @PostConstruct
    public void init() {
        // Spring 注入完成后初始化模块名和执行范围
        parsedModuleNames = resolveModuleNames();
        resolvedScope = resolveScope();
        logStartupInfo();
    }

    @BeforeMethod
    public void setUp() {
        // 每次测试方法执行前重新解析模块名和执行范围（避免并行执行时的线程安全问题）
        // 注意：Spring Boot Test + TestNG 组合下 @BeforeMethod 可能不会被调用，
        // 因此 @PostConstruct 作为兜底初始化，此处做二次保障
        if (parsedModuleNames.isEmpty()) {
            parsedModuleNames = resolveModuleNames();
        }
        if ("full".equals(resolvedScope)) {
            resolvedScope = resolveScope();
        }
        logStartupInfo();
    }

    private void logStartupInfo() {
        log.info("==========================================================");
        log.info("AI测试平台 - 动态用例执行引擎启动");
        log.info("环境: {}", envCode);
        log.info("模块过滤: {}", parsedModuleNames.isEmpty() ? "全部" : parsedModuleNames);
        log.info("执行范围: {} ({})", resolvedScope, "smoke".equals(resolvedScope) ? "仅P0冒烟测试" : "全量执行");
        log.info("失败重试次数: {}", retryCount);
        log.info("==========================================================");
    }

    /**
     * 解析模块名：优先级 JVM参数 > 环境变量 > application.yml
     */
    private List<String> resolveModuleNames() {
        // 1. JVM 参数 -Dtest.modules=user,order
        String jvmModules = System.getProperty("test.modules");
        if (StrUtil.isNotBlank(jvmModules)) {
            log.info("从JVM参数读取模块名: {}", jvmModules);
            return parseModules(jvmModules);
        }

        // 2. 环境变量 TEST_MODULES
        String envModules = System.getenv("TEST_MODULES");
        if (StrUtil.isNotBlank(envModules)) {
            log.info("从环境变量读取模块名: {}", envModules);
            return parseModules(envModules);
        }

        // 3. application.yml 中的 test.modules 配置
        if (StrUtil.isNotBlank(moduleNamesConfig)) {
            log.info("从application.yml读取模块名: {}", moduleNamesConfig);
            return parseModules(moduleNamesConfig);
        }

        log.info("未配置模块名，将执行所有启用用例");
        return Collections.emptyList();
    }

    private List<String> parseModules(String modulesStr) {
        return Arrays.stream(modulesStr.split("[,;，；]"))
                .map(String::trim)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.toList());
    }

    /**
     * 解析执行范围：优先级 JVM参数 > 环境变量 > application.yml > 默认全量
     */
    private String resolveScope() {
        // 1. JVM 参数 -Dtest.scope=smoke
        String jvmScope = System.getProperty("test.scope");
        if (StrUtil.isNotBlank(jvmScope)) {
            log.info("从JVM参数读取执行范围: {}", jvmScope);
            return jvmScope.trim().toLowerCase();
        }

        // 2. 环境变量 TEST_SCOPE
        String envScope = System.getenv("TEST_SCOPE");
        if (StrUtil.isNotBlank(envScope)) {
            log.info("从环境变量读取执行范围: {}", envScope);
            return envScope.trim().toLowerCase();
        }

        // 3. application.yml 中的 test.scope 配置
        if (StrUtil.isNotBlank(scopeConfig)) {
            log.info("从application.yml读取执行范围: {}", scopeConfig);
            return scopeConfig.trim().toLowerCase();
        }

        log.info("未配置执行范围，默认全量执行");
        return "full";
    }

    /**
     * 全量测试 - 从数据库加载并执行全部用例（可通过 -Dtest.scope=smoke 切换为冒烟模式）
     */
    @Test(groups = {"full"}, description = "全量测试-按模块执行")
    @Severity(SeverityLevel.CRITICAL)
    @Step("执行全量测试")
    public void testExecuteByModules() {
        ExecuteRequestDTO request = new ExecuteRequestDTO();
        request.setEnvCode(envCode);
        request.setRetryCount(retryCount);
        request.setScope(resolvedScope);

        if (!parsedModuleNames.isEmpty()) {
            request.setModuleNames(parsedModuleNames);
            Allure.parameter("模块名", String.join(",", parsedModuleNames));
        } else {
            Allure.parameter("模块名", "全部");
        }

        String scopeLabel = "smoke".equals(resolvedScope) ? "冒烟(P0)" : "全量";
        Allure.parameter("执行范围", scopeLabel);
        Allure.parameter("环境", envCode);
        Allure.parameter("重试次数", String.valueOf(retryCount));

        log.info("开始执行测试用例(范围: {})...", scopeLabel);
        ExecuteResultVO result = testExecuteService.execute(request);

        log.info("==========================================================");
        log.info("测试执行完成 - 批次号: {}", result.getBatchNo());
        log.info("总计: {} | 通过: {} | 失败: {} | 跳过: {} | 通过率: {}%",
                result.getTotalCount(), result.getPassCount(),
                result.getFailCount(), result.getSkipCount(), result.getPassRate());
        log.info("总耗时: {}ms", result.getTotalDurationMs());
        log.info("==========================================================");

        // 测试用例数为0时报错
        Assert.assertTrue(result.getTotalCount() > 0,
                "未找到可执行的测试用例！请检查模块名配置是否正确: " + parsedModuleNames);

        // 存在失败用例时TestNG标记为失败
        if (result.getFailCount() > 0) {
            log.error("存在{}个失败用例！", result.getFailCount());
            Assert.fail(String.format("测试失败: 总计%d, 通过%d, 失败%d, 跳过%d",
                    result.getTotalCount(), result.getPassCount(),
                    result.getFailCount(), result.getSkipCount()));
        }
    }

    /**
     * 冒烟测试 - 仅执行 P0 优先级用例，快速验证核心功能
     */
    @Test(groups = {"smoke"}, description = "冒烟测试-仅P0用例快速验证")
    @Severity(SeverityLevel.BLOCKER)
    @Step("执行冒烟测试")
    public void testSmokeExecute() {
        ExecuteRequestDTO request = new ExecuteRequestDTO();
        request.setEnvCode(envCode);
        request.setRetryCount(0); // 冒烟测试不重试
        request.setScope("smoke"); // 强制仅执行 P0 用例

        // 冒烟测试：如果配置了模块名则按模块执行，否则执行全量
        if (!parsedModuleNames.isEmpty()) {
            request.setModuleNames(parsedModuleNames);
        }

        log.info("开始执行冒烟测试(仅P0)...");
        ExecuteResultVO result = testExecuteService.execute(request);

        log.info("冒烟测试完成 - 总计:{} 通过:{} 失败:{}",
                result.getTotalCount(), result.getPassCount(), result.getFailCount());

        if (result.getFailCount() > 0) {
            Assert.fail("冒烟测试存在失败用例！");
        }
    }
}