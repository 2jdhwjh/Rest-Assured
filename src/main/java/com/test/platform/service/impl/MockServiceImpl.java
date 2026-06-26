package com.test.platform.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.test.platform.dto.MockRuleDTO;
import com.test.platform.service.MockService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.File;
import java.io.IOException;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

import static com.github.tomakehurst.wiremock.client.WireMock.*;

/**
 * Mock服务实现 - 基于WireMock，支持规则持久化
 */
@Slf4j
@Service
public class MockServiceImpl implements MockService {

    private WireMockServer wireMockServer;
    private final AtomicLong ruleIdGenerator = new AtomicLong(1);
    private final List<MockRuleDTO> rules = new CopyOnWriteArrayList<>();

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @Value("${test.platform.mock-data-file:data/mock-rules.json}")
    private String mockDataFile;

    @Value("${wiremock.port:9999}")
    private int wiremockPort;

    @PostConstruct
    public void start() {
        try {
            // 加载持久化规则
            loadRulesFromFile();

            // 检查端口是否可用
            checkPortAvailable(wiremockPort);

            wireMockServer = new WireMockServer(wiremockPort);
            wireMockServer.start();
            WireMock.configureFor("localhost", wiremockPort);

            // 重新注册已持久化的规则
            for (MockRuleDTO rule : rules) {
                registerToWireMock(rule);
            }

            log.info("WireMock server started on port {}, loaded {} rules", wiremockPort, rules.size());
        } catch (Exception e) {
            log.error("WireMock failed to start on port {}", wiremockPort, e);
        }
    }

    @PreDestroy
    public void stop() {
        // 关闭前保存规则
        saveRulesToFile();
        if (wireMockServer != null && wireMockServer.isRunning()) {
            wireMockServer.stop();
            log.info("WireMock server stopped, rules persisted");
        }
    }

    @Override
    public List<MockRuleDTO> listRules() {
        return new ArrayList<>(rules);
    }

    @Override
    public MockRuleDTO addRule(MockRuleDTO rule) {
        // 自动生成ID
        if (rule.getId() == null) {
            rule.setId(ruleIdGenerator.getAndIncrement());
        }

        // 检查是否已存在相同路径+方法的规则
        rules.removeIf(r -> r.getUrlPath().equals(rule.getUrlPath())
                && r.getHttpMethod().equalsIgnoreCase(rule.getHttpMethod())
                && !r.getId().equals(rule.getId()));

        rules.add(rule);
        registerToWireMock(rule);
        saveRulesToFile();

        log.info("Mock rule added: {} {} -> HTTP {}", rule.getHttpMethod(), rule.getUrlPath(), rule.getResponseStatus());
        return rule;
    }

    @Override
    public MockRuleDTO updateRule(MockRuleDTO rule) {
        // 删除旧规则
        rules.removeIf(r -> r.getId().equals(rule.getId()));
        // 重置WireMock
        wireMockServer.resetAll();
        rules.add(rule);

        // 重新注册所有规则
        for (MockRuleDTO r : rules) {
            registerToWireMock(r);
        }
        saveRulesToFile();
        log.info("Mock rule updated: {} {} (id={})", rule.getHttpMethod(), rule.getUrlPath(), rule.getId());
        return rule;
    }

    @Override
    public void deleteRule(Long id) {
        rules.removeIf(r -> r.getId().equals(id));
        wireMockServer.resetAll();
        // 重新注册剩余规则
        for (MockRuleDTO r : rules) {
            registerToWireMock(r);
        }
        saveRulesToFile();
        log.info("Mock rule deleted: id={}, remaining {} rules", id, rules.size());
    }

    @Override
    public void resetAll() {
        rules.clear();
        if (wireMockServer != null) {
            wireMockServer.resetAll();
        }
        saveRulesToFile();
        log.info("All mock rules cleared");
    }

    // ===================== 私有辅助方法 =====================

    /**
     * 检查端口是否可用，不可用则抛出异常
     */
    private void checkPortAvailable(int port) {
        try (ServerSocket ss = new ServerSocket(port)) {
            // 端口可用，立即关闭
        } catch (IOException e) {
            throw new IllegalStateException("Port " + port + " is already in use", e);
        }
    }

    /**
     * 注册单条规则到WireMock
     */
    private void registerToWireMock(MockRuleDTO rule) {
        wireMockServer.stubFor(
                request(rule.getHttpMethod(), urlEqualTo(rule.getUrlPath()))
                        .willReturn(aResponse()
                                .withStatus(rule.getResponseStatus() != null ? rule.getResponseStatus() : 200)
                                .withHeader("Content-Type", "application/json")
                                .withBody(rule.getResponseBody() != null ? rule.getResponseBody() : "{}")
                                .withFixedDelay(rule.getDelayMs() != null ? rule.getDelayMs() : 0))
        );
    }

    /**
     * 从JSON文件加载规则
     */
    private void loadRulesFromFile() {
        File file = new File(mockDataFile);
        if (!file.exists()) {
            log.info("Mock rules file not found, using empty ruleset: {}", mockDataFile);
            return;
        }
        try {
            List<MockRuleDTO> loaded = objectMapper.readValue(file,
                    new TypeReference<List<MockRuleDTO>>() {});
            if (loaded != null) {
                rules.addAll(loaded);
                // 恢复ID计数器
                loaded.stream().mapToLong(MockRuleDTO::getId).max()
                        .ifPresent(maxId -> ruleIdGenerator.set(maxId + 1));
                log.info("Loaded {} mock rules from file", loaded.size());
            }
        } catch (IOException e) {
            log.error("Failed to load mock rules from file: {}", mockDataFile, e);
        }
    }

    /**
     * 保存规则到JSON文件
     */
    private void saveRulesToFile() {
        try {
            File file = new File(mockDataFile);
            File parentDir = file.getParentFile();
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs();
            }
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(file, rules);
            log.debug("Mock rules persisted to: {}, total {} rules", mockDataFile, rules.size());
        } catch (IOException e) {
            log.error("Failed to save mock rules to file: {}", mockDataFile, e);
        }
    }
}