package com.test.platform.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.test.platform.entity.ApiDocument;
import com.test.platform.entity.TestCase;
import com.test.platform.entity.TestCaseResult;
import com.test.platform.entity.TestExecuteRecord;
import com.test.platform.mapper.ApiDocumentMapper;
import com.test.platform.mapper.TestCaseMapper;
import com.test.platform.mapper.TestCaseResultMapper;
import com.test.platform.mapper.TestExecuteRecordMapper;
import com.test.platform.service.AiEvaluateService;
import com.test.platform.service.AiServiceFactory;
import com.test.platform.vo.AiEvaluateResultVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * AI智能评估服务实现
 *
 * <p>评估流程：</p>
 * <ol>
 *   <li>获取指定批次/接口的所有执行结果</li>
 *   <li>构建评估请求（接口定义 + 执行结果）</li>
 *   <li>调用AI大模型进行语义级评估</li>
 *   <li>解析AI返回的评估结果JSON</li>
 *   <li>聚合统计：假阳性/假阴性/质量评分</li>
 * </ol>
 */
@Slf4j
@Service
public class AiEvaluateServiceImpl implements AiEvaluateService {

    @Autowired
    private TestExecuteRecordMapper testExecuteRecordMapper;

    @Autowired
    private TestCaseResultMapper testCaseResultMapper;

    @Autowired
    private TestCaseMapper testCaseMapper;

    @Autowired
    private ApiDocumentMapper apiDocumentMapper;

    @Autowired
    private AiServiceFactory aiServiceFactory;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public AiEvaluateResultVO evaluateBatch(String batchNo, String modelCode) {
        TestExecuteRecord record = testExecuteRecordMapper.selectByBatchNo(batchNo);
        if (record == null) {
            throw new RuntimeException("批次号不存在: " + batchNo);
        }

        List<TestCaseResult> results = testCaseResultMapper.selectByBatchNo(batchNo);
        if (results.isEmpty()) {
            throw new RuntimeException("批次没有执行结果: " + batchNo);
        }

        // 找到该批次关联的接口文档（通过第一条用例查找）
        ApiDocument apiDoc = findApiDocByResults(results);
        if (apiDoc == null) {
            throw new RuntimeException("无法找到关联的接口文档");
        }

        return doEvaluate(batchNo, apiDoc, results, modelCode);
    }

    @Override
    public AiEvaluateResultVO evaluateByApiDoc(Long apiDocId, String modelCode) {
        ApiDocument apiDoc = apiDocumentMapper.selectById(apiDocId);
        if (apiDoc == null) {
            throw new RuntimeException("接口文档不存在: " + apiDocId);
        }

        // 获取该接口关联的所有用例的执行结果
        List<TestCase> cases = testCaseMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TestCase>()
                        .eq(TestCase::getRequestUrl, apiDoc.getApiPath()));
        if (cases.isEmpty()) {
            throw new RuntimeException("该接口没有关联的测试用例");
        }

        List<TestCaseResult> allResults = new ArrayList<>();
        for (TestCase tc : cases) {
            // 根据caseName查找执行结果
            List<TestCaseResult> caseResults = testCaseResultMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TestCaseResult>()
                            .eq(TestCaseResult::getCaseId, tc.getId())
                            .orderByDesc(TestCaseResult::getCreateTime)
                            .last("LIMIT 1"));
            allResults.addAll(caseResults);
        }

        if (allResults.isEmpty()) {
            throw new RuntimeException("该接口没有执行结果记录");
        }

        return doEvaluate("API-" + apiDocId, apiDoc, allResults, modelCode);
    }

    /**
     * 核心评估逻辑
     */
    private AiEvaluateResultVO doEvaluate(String ref, ApiDocument apiDoc,
                                           List<TestCaseResult> results, String modelCode) {
        log.info("开始AI评估: ref={}, resultsCount={}, model={}", ref, results.size(), modelCode);

        // 1. 获取AI服务
        com.test.platform.service.AiService aiService = aiServiceFactory.getAiService(modelCode);

        // 2. 构建执行结果数据
        List<Map<String, Object>> execData = results.stream().map(r -> {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("caseName", r.getCaseName());
            data.put("caseType", findCaseType(r.getCaseId()));
            data.put("requestMethod", r.getRequestMethod());
            data.put("requestUrl", r.getRequestUrl());
            data.put("requestBody", r.getRequestBody());
            data.put("responseStatusCode", r.getResponseStatusCode());
            data.put("responseBody", r.getResponseBody());
            data.put("assertResults", r.getAssertResults());
            data.put("ruleStatus", r.getStatus());
            data.put("exceptionStack", r.getExceptionStack());
            return data;
        }).collect(Collectors.toList());

        // 3. 调用AI评估
        String aiResponse = aiService.evaluateExecutionResults(apiDoc, execData);
        log.info("AI评估原始响应(length={}): {}", aiResponse.length(),
                aiResponse.length() > 500 ? aiResponse.substring(0, 500) + "..." : aiResponse);

        // 4. 解析AI评估结果
        AiEvaluateResultVO result = new AiEvaluateResultVO();
        result.setTargetRef(ref);
        result.setTotalCount(results.size());

        try {
            List<Map<String, Object>> evalList = parseAiEvalResponse(aiResponse);
            int aiPass = 0, aiFail = 0, falsePos = 0, falseNeg = 0, totalScore = 0;

            List<AiEvaluateResultVO.EvalDetail> details = new ArrayList<>();
            for (Map<String, Object> eval : evalList) {
                AiEvaluateResultVO.EvalDetail detail = new AiEvaluateResultVO.EvalDetail();
                detail.setCaseIndex(toInt(eval.get("caseIndex")));
                detail.setCaseName(String.valueOf(eval.getOrDefault("caseName", "未知")));
                detail.setRuleStatus(String.valueOf(eval.getOrDefault("ruleStatus", "UNKNOWN")));
                detail.setAiStatus(String.valueOf(eval.getOrDefault("aiStatus", "TRUE_PASS")));
                detail.setBusinessCorrect(toBool(eval.get("businessCorrect")));
                detail.setFalsePositive(toBool(eval.get("falsePositive")));
                detail.setFalseNegative(toBool(eval.get("falseNegative")));
                detail.setQualityScore(toInt(eval.get("qualityScore")));
                detail.setComment(String.valueOf(eval.getOrDefault("comment", "")));
                details.add(detail);

                // 统计
                String aiStatus = detail.getAiStatus();
                if ("TRUE_PASS".equals(aiStatus) || "FALSE_FAIL".equals(aiStatus)) {
                    aiPass++;
                } else {
                    aiFail++;
                }
                if (Boolean.TRUE.equals(detail.getFalsePositive())) falsePos++;
                if (Boolean.TRUE.equals(detail.getFalseNegative())) falseNeg++;
                totalScore += detail.getQualityScore();
            }

            result.setDetails(details);
            result.setAiPassCount(aiPass);
            result.setAiFailCount(aiFail);
            result.setFalsePositiveCount(falsePos);
            result.setFalseNegativeCount(falseNeg);
            result.setOverallQualityScore(details.isEmpty() ? 0 : totalScore / details.size());

            // 生成改进建议
            result.setSuggestions(generateSuggestions(details, apiDoc));

        } catch (Exception e) {
            log.error("解析AI评估结果失败", e);
            result.setSuggestions("AI评估解析失败: " + e.getMessage());
        }

        log.info("AI评估完成: ref={}, AI通过={}, AI失败={}, 假阳性={}, 假阴性={}, 综合评分={}",
                ref, result.getAiPassCount(), result.getAiFailCount(),
                result.getFalsePositiveCount(), result.getFalseNegativeCount(),
                result.getOverallQualityScore());
        return result;
    }

    /**
     * 根据执行结果查找关联的接口文档
     */
    private ApiDocument findApiDocByResults(List<TestCaseResult> results) {
        for (TestCaseResult r : results) {
            if (r.getCaseId() != null) {
                TestCase tc = testCaseMapper.selectById(r.getCaseId());
                if (tc != null && tc.getRequestUrl() != null) {
                    List<ApiDocument> docs = apiDocumentMapper.selectList(
                            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ApiDocument>()
                                    .eq(ApiDocument::getApiPath, tc.getRequestUrl())
                                    .last("LIMIT 1"));
                    if (!docs.isEmpty()) return docs.get(0);
                }
            }
        }
        return null;
    }

    /**
     * 查找用例类型
     */
    private String findCaseType(Long caseId) {
        if (caseId == null) return "unknown";
        TestCase tc = testCaseMapper.selectById(caseId);
        return tc != null && tc.getCaseType() != null ? tc.getCaseType() : "unknown";
    }

    /**
     * 解析AI评估响应JSON
     */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseAiEvalResponse(String aiResponse) {
        try {
            String cleaned = aiResponse.trim();
            // 清理Markdown
            if (cleaned.startsWith("```json")) cleaned = cleaned.substring(7);
            if (cleaned.startsWith("```")) cleaned = cleaned.substring(3);
            if (cleaned.endsWith("```")) cleaned = cleaned.substring(0, cleaned.length() - 3);
            cleaned = cleaned.trim();

            int arrayStart = cleaned.indexOf('[');
            int arrayEnd = cleaned.lastIndexOf(']');
            if (arrayStart >= 0 && arrayEnd > arrayStart) {
                cleaned = cleaned.substring(arrayStart, arrayEnd + 1);
            }

            return objectMapper.readValue(cleaned,
                    new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            log.error("解析AI评估响应失败", e);
            return Collections.emptyList();
        }
    }

    /**
     * 根据评估详情生成改进建议
     */
    private String generateSuggestions(List<AiEvaluateResultVO.EvalDetail> details, ApiDocument apiDoc) {
        StringBuilder sb = new StringBuilder();
        long falsePositives = details.stream().filter(d -> Boolean.TRUE.equals(d.getFalsePositive())).count();
        long falseNegatives = details.stream().filter(d -> Boolean.TRUE.equals(d.getFalseNegative())).count();
        double avgScore = details.stream().mapToInt(AiEvaluateResultVO.EvalDetail::getQualityScore).average().orElse(0);

        if (falsePositives > 0) {
            sb.append(String.format("⚠️ 发现%d个假阳性用例（规则通过但实际数据异常），建议增强断言规则。", falsePositives));
        }
        if (falseNegatives > 0) {
            sb.append(String.format("⚠️ 发现%d个假阴性用例（规则失败但实际符合预期），建议调整断言期望值。", falseNegatives));
        }
        if (avgScore < 60) {
            sb.append(String.format("📉 整体质量评分较低(%.0f/100)，建议重新审视接口[%s]的测试覆盖策略。", avgScore,
                    apiDoc.getApiName()));
        } else if (avgScore >= 80) {
            sb.append(String.format("✅ 整体质量评分较高(%.0f/100)，接口[%s]的测试覆盖较为完善。", avgScore,
                    apiDoc.getApiName()));
        }

        if (sb.length() == 0) {
            sb.append("评估完成，未发现明显问题。");
        }
        return sb.toString();
    }

    private int toInt(Object value) {
        if (value == null) return 0;
        if (value instanceof Number) return ((Number) value).intValue();
        try { return Integer.parseInt(value.toString()); } catch (Exception e) { return 0; }
    }

    private boolean toBool(Object value) {
        if (value == null) return false;
        if (value instanceof Boolean) return (Boolean) value;
        return "true".equalsIgnoreCase(value.toString());
    }
}
