package com.test.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.test.platform.common.Constants;
import com.test.platform.entity.ApiDocument;
import com.test.platform.entity.TestCase;
import com.test.platform.entity.TestCaseResult;
import com.test.platform.entity.TestExecuteRecord;
import com.test.platform.mapper.ApiDocumentMapper;
import com.test.platform.mapper.TestCaseMapper;
import com.test.platform.mapper.TestCaseResultMapper;
import com.test.platform.mapper.TestExecuteRecordMapper;
import com.test.platform.service.AiRagService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * RAG知识检索增强服务实现
 *
 * <p>三级检索策略：</p>
 * <ol>
 *   <li>L1-相似接口：按模块+路径前缀检索同类型API文档</li>
 *   <li>L2-优质模板：检索通过率≥80%的执行记录对应的用例作为模板</li>
 *   <li>L3-执行模式：提取历史上同类型接口的成功断言规则</li>
 * </ol>
 */
@Slf4j
@Service
public class AiRagServiceImpl implements AiRagService {

    @Autowired
    private ApiDocumentMapper apiDocumentMapper;

    @Autowired
    private TestCaseMapper testCaseMapper;

    @Autowired
    private TestCaseResultMapper testCaseResultMapper;

    @Autowired
    private TestExecuteRecordMapper testExecuteRecordMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final int DEFAULT_LIMIT = 5;

    @Override
    public String buildRagContext(ApiDocument apiDoc) {
        StringBuilder context = new StringBuilder();
        context.append("\n## 知识库参考信息（RAG增强上下文）\n");

        // L1: 相似接口
        List<ApiDocument> similarApis = retrieveSimilarApis(apiDoc, DEFAULT_LIMIT);
        if (!similarApis.isEmpty()) {
            context.append("\n### 相似接口参考\n");
            context.append("以下是与当前接口同模块/同路径前缀的接口定义，请注意保持测试风格一致：\n\n");
            for (int i = 0; i < similarApis.size(); i++) {
                ApiDocument sim = similarApis.get(i);
                context.append(String.format("%d. **%s** - %s %s (模块:%s)\n",
                        i + 1, sim.getApiName(), sim.getRequestMethod(), sim.getApiPath(),
                        sim.getModuleName() != null ? sim.getModuleName() : "未分类"));
            }
        }

        // L2: 优质用例模板
        List<Map<String, Object>> templates = retrieveQualityTemplates(apiDoc, DEFAULT_LIMIT);
        if (!templates.isEmpty()) {
            context.append("\n### 历史优质用例模板\n");
            context.append("以下是历史上执行通过率高的测试用例，可参考其结构和断言设计：\n\n");
            for (int i = 0; i < templates.size(); i++) {
                Map<String, Object> t = templates.get(i);
                context.append(String.format("%d. **%s** [%s] %s %s\n",
                        i + 1,
                        t.getOrDefault("caseName", "未命名"),
                        t.getOrDefault("caseType", "positive"),
                        t.getOrDefault("requestMethod", "GET"),
                        t.getOrDefault("requestUrl", "/")));
                if (t.get("assertRules") != null) {
                    context.append(String.format("   断言: %s\n", t.get("assertRules")));
                }
            }
        }

        // L3: 执行模式
        List<Map<String, Object>> patterns = retrieveExecutionPatterns(apiDoc, 3);
        if (!patterns.isEmpty()) {
            context.append("\n### 历史执行模式参考\n");
            context.append("以下是同类型接口的成功断言模式：\n\n");
            for (int i = 0; i < patterns.size(); i++) {
                Map<String, Object> p = patterns.get(i);
                context.append(String.format("%d. 用例[%s] HTTP方法=%s → 常用断言: %s\n",
                        i + 1,
                        p.getOrDefault("caseName", "未知"),
                        p.getOrDefault("requestMethod", "GET"),
                        p.getOrDefault("assertPattern", "无")));
            }
        }

        context.append("\n---\n");
        context.append("请参考上述知识库信息，生成更高质量、更符合项目规范的测试用例。\n");

        log.info("RAG上下文构建完成: 相似接口{}个, 优质模板{}个, 执行模式{}个",
                similarApis.size(), templates.size(), patterns.size());
        return context.toString();
    }

    @Override
    public List<ApiDocument> retrieveSimilarApis(ApiDocument apiDoc, int limit) {
        try {
            // 策略1：同模块
            if (apiDoc.getModuleName() != null && !apiDoc.getModuleName().isBlank()) {
                List<ApiDocument> docs = apiDocumentMapper.selectList(
                        new LambdaQueryWrapper<ApiDocument>()
                                .eq(ApiDocument::getModuleName, apiDoc.getModuleName())
                                .ne(ApiDocument::getId, apiDoc.getId())
                                .last("LIMIT " + limit));
                if (!docs.isEmpty()) return docs;
            }

            // 策略2：同请求方式
            if (apiDoc.getRequestMethod() != null) {
                List<ApiDocument> docs = apiDocumentMapper.selectList(
                        new LambdaQueryWrapper<ApiDocument>()
                                .eq(ApiDocument::getRequestMethod, apiDoc.getRequestMethod())
                                .ne(ApiDocument::getId, apiDoc.getId())
                                .last("LIMIT " + limit));
                if (!docs.isEmpty()) return docs;
            }

            // 策略3：同路径前缀
            if (apiDoc.getApiPath() != null && apiDoc.getApiPath().length() > 2) {
                String prefix = apiDoc.getApiPath().substring(0,
                        Math.min(apiDoc.getApiPath().length(), apiDoc.getApiPath().lastIndexOf('/') > 0
                                ? apiDoc.getApiPath().lastIndexOf('/') : apiDoc.getApiPath().length()));
                List<ApiDocument> docs = apiDocumentMapper.selectList(
                        new LambdaQueryWrapper<ApiDocument>()
                                .likeRight(ApiDocument::getApiPath, prefix)
                                .ne(ApiDocument::getId, apiDoc.getId())
                                .last("LIMIT " + limit));
                return docs;
            }
        } catch (Exception e) {
            log.warn("检索相似接口失败: {}", e.getMessage());
        }
        return Collections.emptyList();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> retrieveQualityTemplates(ApiDocument apiDoc, int limit) {
        List<Map<String, Object>> templates = new ArrayList<>();
        try {
            // 查找通过率≥80%的执行记录
            List<TestExecuteRecord> highQualityRecords = testExecuteRecordMapper.selectList(
                    new LambdaQueryWrapper<TestExecuteRecord>()
                            .ge(TestExecuteRecord::getPassRate, 80)
                            .orderByDesc(TestExecuteRecord::getCreateTime)
                            .last("LIMIT 10"));

            if (highQualityRecords.isEmpty()) return templates;

            Set<Long> addedCaseIds = new HashSet<>();
            for (TestExecuteRecord record : highQualityRecords) {
                if (templates.size() >= limit) break;

                List<TestCaseResult> results = testCaseResultMapper.selectByBatchNo(record.getBatchNo());
                for (TestCaseResult result : results) {
                    if (templates.size() >= limit) break;
                    if (Constants.STATUS_PASS.equals(result.getStatus())
                            && !addedCaseIds.contains(result.getCaseId())) {
                        TestCase tc = testCaseMapper.selectById(result.getCaseId());
                        if (tc != null) {
                            Map<String, Object> template = new LinkedHashMap<>();
                            template.put("caseName", tc.getCaseName());
                            template.put("caseType", tc.getCaseType());
                            template.put("requestMethod", tc.getRequestMethod());
                            template.put("requestUrl", tc.getRequestUrl());
                            template.put("assertRules", tc.getAssertRules());
                            template.put("priority", tc.getPriority());
                            templates.add(template);
                            addedCaseIds.add(result.getCaseId());
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("检索优质用例模板失败: {}", e.getMessage());
        }
        return templates;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> retrieveExecutionPatterns(ApiDocument apiDoc, int limit) {
        List<Map<String, Object>> patterns = new ArrayList<>();
        try {
            // 找同请求方式的成功用例
            if (apiDoc.getRequestMethod() == null) return patterns;

            List<TestExecuteRecord> allRecords = testExecuteRecordMapper.selectList(
                    new LambdaQueryWrapper<TestExecuteRecord>()
                            .orderByDesc(TestExecuteRecord::getCreateTime)
                            .last("LIMIT 20"));

            for (TestExecuteRecord record : allRecords) {
                if (patterns.size() >= limit) break;

                List<TestCaseResult> results = testCaseResultMapper.selectByBatchNo(record.getBatchNo());
                for (TestCaseResult result : results) {
                    if (patterns.size() >= limit) break;
                    if (Constants.STATUS_PASS.equals(result.getStatus())) {
                        TestCase tc = testCaseMapper.selectById(result.getCaseId());
                        if (tc != null
                                && apiDoc.getRequestMethod().equalsIgnoreCase(tc.getRequestMethod())
                                && tc.getAssertRules() != null) {
                            Map<String, Object> pattern = new LinkedHashMap<>();
                            pattern.put("caseName", tc.getCaseName());
                            pattern.put("requestMethod", tc.getRequestMethod());
                            pattern.put("assertPattern", tc.getAssertRules());
                            patterns.add(pattern);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("检索执行模式失败: {}", e.getMessage());
        }
        return patterns;
    }
}
