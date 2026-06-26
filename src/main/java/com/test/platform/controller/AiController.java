package com.test.platform.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.test.platform.common.Result;
import com.test.platform.common.ResultCode;
import com.test.platform.dto.AiGenerateDTO;
import com.test.platform.entity.ApiDocument;
import com.test.platform.entity.TestCase;
import com.test.platform.mapper.ApiDocumentMapper;
import com.test.platform.mapper.TestCaseMapper;
import com.test.platform.service.AiEvaluateService;
import com.test.platform.service.AiRagService;
import com.test.platform.service.AiServiceFactory;
import com.test.platform.service.FileParseService;
import com.test.platform.vo.AiEvaluateResultVO;
import com.test.platform.vo.AiGenerateResultVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

/**
 * AI测试用例生成控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/ai")
@Tag(name = "AI测试用例生成", description = "基于大模型的测试用例自动生成")
public class AiController {

    @Autowired
    private AiServiceFactory aiServiceFactory;

    @Autowired
    private AiRagService aiRagService;

    @Autowired
    private AiEvaluateService aiEvaluateService;

    @Autowired
    private FileParseService fileParseService;

    @Autowired
    private ApiDocumentMapper apiDocumentMapper;

    @Autowired
    private TestCaseMapper testCaseMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 根据接口文档ID触发AI生成用例
     */
    @PostMapping("/generate")
    @Operation(summary = "AI生成测试用例", description = "根据接口文档ID触发AI自动生成多场景测试用例")
    public Result<AiGenerateResultVO> generate(@Valid @RequestBody AiGenerateDTO dto) {
        ApiDocument apiDoc = apiDocumentMapper.selectById(dto.getApiDocId());
        if (apiDoc == null) {
            return Result.fail(ResultCode.DATA_NOT_FOUND, "接口文档不存在");
        }

        // 策略模式获取对应的AI服务
        com.test.platform.service.AiService aiService;
        try {
            aiService = aiServiceFactory.getAiService(dto.getModelCode());
        } catch (RuntimeException e) {
            log.error("获取AI服务失败: modelCode={}", dto.getModelCode(), e);
            return Result.fail(ResultCode.AI_GENERATE_FAIL, "AI服务不可用: " + e.getMessage());
        }

        // 1. 调用AI生成用例JSON
        String aiResponse;
        try {
            aiResponse = aiService.generateTestCases(apiDoc, dto.getCount());
        } catch (RuntimeException e) {
            log.error("AI调用失败: model={}, apiDocId={}", dto.getModelCode(), dto.getApiDocId(), e);
            return Result.fail(ResultCode.AI_GENERATE_FAIL, "AI生成失败: " + e.getMessage());
        }
        log.info("AI生成用例原始响应(length={}): {}", aiResponse.length(),
                aiResponse.length() > 500 ? aiResponse.substring(0, 500) + "..." : aiResponse);

        // 2. 解析JSON → TestCase实体列表
        List<Map<String, Object>> generatedCases = parseAiResponse(aiResponse);
        logParsedResult(generatedCases, "generate");
        // 2.5 字段名标准化：映射AI可能使用的各种键名到标准键名
        generatedCases = normalizeCaseMaps(generatedCases);
        if (generatedCases.isEmpty()) {
            return Result.fail(ResultCode.AI_GENERATE_FAIL, "AI未能生成有效用例，请重试或调整提示词");
        }

        // 3. 校验 + 去重 + 入库
        AiGenerateResultVO result = new AiGenerateResultVO();
        result.setGeneratedCount(generatedCases.size());
        result.setCases(new ArrayList<>());

        int savedCount = 0, failedCount = 0, skippedCount = 0;
        boolean overwrite = dto.getOverwrite() != null && dto.getOverwrite();

        for (Map<String, Object> caseMap : generatedCases) {
            AiGenerateResultVO.GeneratedCase gc = new AiGenerateResultVO.GeneratedCase();
            String caseName = (String) caseMap.getOrDefault("caseName", "未命名用例");
            gc.setCaseName(caseName);
            gc.setCaseType((String) caseMap.get("caseType"));
            gc.setPriority((String) caseMap.get("priority"));

            try {
                // 基础字段校验
                String validationError = validateCaseFields(caseMap);
                if (validationError != null) {
                    gc.setStatus("FAIL");
                    gc.setErrorMsg(validationError);
                    result.getCases().add(gc);
                    failedCount++;
                    continue;
                }

                // 去重检查
                if (!overwrite) {
                    int existCount = testCaseMapper.countByCaseName(caseName);
                    if (existCount > 0) {
                        gc.setStatus("SKIP");
                        gc.setErrorMsg("用例名已存在，跳过");
                        result.getCases().add(gc);
                        skippedCount++;
                        continue;
                    }
                }

                // 构建TestCase实体并入库
                TestCase tc = buildTestCase(caseMap, apiDoc);
                testCaseMapper.insert(tc);
                gc.setStatus("SAVED");
                result.getCases().add(gc);
                savedCount++;

            } catch (Exception e) {
                log.error("AI用例入库失败: {}", caseName, e);
                gc.setStatus("FAIL");
                gc.setErrorMsg("入库异常: " + e.getMessage());
                result.getCases().add(gc);
                failedCount++;
            }
        }

        result.setSavedCount(savedCount);
        result.setFailedCount(failedCount);
        result.setSkippedCount(skippedCount);

        log.info("AI用例生成完成: model={}, apiDocId={}, 生成{}条, 入库{}条, 失败{}条, 跳过{}条",
                dto.getModelCode(), dto.getApiDocId(), generatedCases.size(), savedCount, failedCount, skippedCount);
        return Result.success(result);
    }

    /**
     * 导入接口文档文件并AI生成用例
     * <p>支持的文件格式：</p>
     * <ul>
     *   <li>OpenAPI/Swagger JSON (.json) - 程序化解析</li>
     *   <li>OpenAPI/Swagger YAML (.yaml/.yml) - 程序化解析</li>
     *   <li>Postman Collection (.json) - 程序化解析</li>
     *   <li>Excel (.xlsx/.xls) - AI智能提取接口定义</li>
     *   <li>HAR抓包文件 (.har) - AI智能提取</li>
     *   <li>文本/标记语言 (.txt/.md/.csv) - AI智能提取</li>
     *   <li>cURL命令文本 - AI智能提取</li>
     *   <li>其他格式 - AI兜底提取</li>
     * </ul>
     */
    @PostMapping(value = "/import-and-generate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "导入接口文件并AI生成用例",
            description = "上传Swagger/OpenAPI/Postman/Excel/HAR/文本等格式文件，自动解析接口并调用AI生成测试用例")
    public Result<AiGenerateResultVO> importAndGenerate(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "modelCode", required = false, defaultValue = "doubao") String modelCode,
            @RequestParam(value = "count", defaultValue = "5") int count,
            @RequestParam(value = "overwrite", defaultValue = "false") boolean overwrite) {

        if (file.isEmpty()) {
            return Result.fail(ResultCode.PARAM_MISSING, "上传文件为空");
        }

        try {
            // 1. 使用FileParseService解析文件 → ApiDocument列表
            List<ApiDocument> apiDocs = fileParseService.parse(file, modelCode);

            if (apiDocs.isEmpty()) {
                return Result.fail(ResultCode.BUSINESS_ERROR,
                        "未能从文件中解析到有效接口，请确认文件内容包含API接口定义");
            }

            log.info("解析到{}个接口定义 (来源: {})", apiDocs.size(), file.getOriginalFilename());

            // 2. 保存ApiDocument到数据库
            for (ApiDocument doc : apiDocs) {
                apiDocumentMapper.insert(doc);
            }

            // 3. 获取AI服务
            com.test.platform.service.AiService aiService;
            try {
                aiService = aiServiceFactory.getAiService(modelCode);
            } catch (RuntimeException e) {
                log.error("获取AI服务失败: modelCode={}", modelCode, e);
                return Result.fail(ResultCode.AI_GENERATE_FAIL, "AI服务不可用: " + e.getMessage());
            }

            // 4. 对每个接口生成测试用例
            AiGenerateResultVO totalResult = new AiGenerateResultVO();
            totalResult.setCases(new ArrayList<>());
            totalResult.setErrors(new ArrayList<>());
            int totalGenerated = 0, totalSaved = 0, totalFailed = 0, totalSkipped = 0;

            for (ApiDocument apiDoc : apiDocs) {
                try {
                    String aiResponse = aiService.generateTestCases(apiDoc, count);
                    List<Map<String, Object>> generatedCases = parseAiResponse(aiResponse);
                    logParsedResult(generatedCases, "import-[" + apiDoc.getApiName() + "]");
                    generatedCases = normalizeCaseMaps(generatedCases);

                    if (generatedCases.isEmpty()) {
                        String warnMsg = "接口[" + apiDoc.getApiName() + "] AI未返回有效用例，已跳过";
                        log.warn(warnMsg);
                        totalResult.getErrors().add(warnMsg);
                        continue;
                    }

                    for (Map<String, Object> caseMap : generatedCases) {
                        AiGenerateResultVO.GeneratedCase gc = new AiGenerateResultVO.GeneratedCase();
                        String caseName = (String) caseMap.getOrDefault("caseName", "未命名用例");
                        gc.setCaseName(caseName);
                        gc.setCaseType((String) caseMap.get("caseType"));
                        gc.setPriority((String) caseMap.get("priority"));
                        totalGenerated++;

                        try {
                            String validationError = validateCaseFields(caseMap);
                            if (validationError != null) {
                                gc.setStatus("FAIL");
                                gc.setErrorMsg(validationError);
                                totalResult.getCases().add(gc);
                                totalFailed++;
                                continue;
                            }

                            if (!overwrite) {
                                int existCount = testCaseMapper.countByCaseName(caseName);
                                if (existCount > 0) {
                                    gc.setStatus("SKIP");
                                    gc.setErrorMsg("用例名已存在，跳过");
                                    totalResult.getCases().add(gc);
                                    totalSkipped++;
                                    continue;
                                }
                            }

                            TestCase tc = buildTestCase(caseMap, apiDoc);
                            testCaseMapper.insert(tc);
                            gc.setStatus("SAVED");
                            totalResult.getCases().add(gc);
                            totalSaved++;

                        } catch (Exception e) {
                            log.error("用例入库失败: {}", caseName, e);
                            gc.setStatus("FAIL");
                            gc.setErrorMsg("入库异常: " + e.getMessage());
                            totalResult.getCases().add(gc);
                            totalFailed++;
                        }
                    }
                } catch (Exception e) {
                    String errMsg = "接口[" + apiDoc.getApiName() + "] AI生成失败: " + e.getMessage();
                    log.error(errMsg, e);
                    totalResult.getErrors().add(errMsg);
                }
            }

            totalResult.setGeneratedCount(totalGenerated);
            totalResult.setSavedCount(totalSaved);
            totalResult.setFailedCount(totalFailed);
            totalResult.setSkippedCount(totalSkipped);

            log.info("批量AI生成完成: 导入{}个接口, 生成{}条用例, 入库{}条", apiDocs.size(), totalGenerated, totalSaved);
            return Result.success(totalResult);

        } catch (Exception e) {
            log.error("导入接口文件并生成用例失败", e);
            return Result.fail(ResultCode.BUSINESS_ERROR, "处理失败: " + e.getMessage());
        }
    }

    // ===================== 私有辅助方法 =====================

    /**
     * RAG增强生成测试用例
     * <p>使用知识库检索增强生成质量，count设为0或-1表示由AI自动决定最优数量</p>
     */
    @PostMapping("/generate-with-rag")
    @Operation(summary = "RAG增强生成测试用例",
            description = "使用知识库检索增强上下文，AI自动决定最优用例数量，生成更高质量的测试用例")
    public Result<AiGenerateResultVO> generateWithRag(@Valid @RequestBody AiGenerateDTO dto) {
        ApiDocument apiDoc = apiDocumentMapper.selectById(dto.getApiDocId());
        if (apiDoc == null) {
            return Result.fail(ResultCode.DATA_NOT_FOUND, "接口文档不存在");
        }

        com.test.platform.service.AiService aiService;
        try {
            aiService = aiServiceFactory.getAiService(dto.getModelCode());
        } catch (RuntimeException e) {
            return Result.fail(ResultCode.AI_GENERATE_FAIL, "AI服务不可用: " + e.getMessage());
        }

        // 1. RAG检索知识上下文
        String ragContext = aiRagService.buildRagContext(apiDoc);
        log.info("RAG上下文已构建，开始增强生成");

        // 2. AI RAG增强生成（count<=0时AI自动决定数量）
        String aiResponse;
        try {
            aiResponse = aiService.generateTestCasesWithRag(apiDoc, ragContext,
                    dto.getCount() != null ? dto.getCount() : 0);
        } catch (RuntimeException e) {
            log.error("RAG增强生成失败", e);
            return Result.fail(ResultCode.AI_GENERATE_FAIL, "RAG生成失败: " + e.getMessage());
        }
        log.info("RAG增强生成原始响应(length={}): {}", aiResponse.length(),
                aiResponse.length() > 500 ? aiResponse.substring(0, 500) + "..." : aiResponse);

        // 3. 解析、标准化、校验、入库
        List<Map<String, Object>> generatedCases = parseAiResponse(aiResponse);
        logParsedResult(generatedCases, "rag-generate");
        generatedCases = normalizeCaseMaps(generatedCases);

        if (generatedCases.isEmpty()) {
            return Result.fail(ResultCode.AI_GENERATE_FAIL, "AI未能生成有效用例，请重试");
        }

        return saveGeneratedCases(generatedCases, apiDoc, dto.getOverwrite() != null && dto.getOverwrite());
    }

    /**
     * AI智能评估执行结果
     */
    @PostMapping("/evaluate/{batchNo}")
    @Operation(summary = "AI评估执行结果",
            description = "使用AI对指定批次的测试执行结果进行语义级质量评估，检测假阳性/假阴性")
    public Result<AiEvaluateResultVO> evaluateResults(
            @PathVariable String batchNo,
            @RequestParam(value = "modelCode", required = false, defaultValue = "doubao") String modelCode) {
        try {
            AiEvaluateResultVO result = aiEvaluateService.evaluateBatch(batchNo, modelCode);
            return Result.success(result);
        } catch (RuntimeException e) {
            log.error("AI评估失败: batchNo={}", batchNo, e);
            return Result.fail(ResultCode.AI_GENERATE_FAIL, "AI评估失败: " + e.getMessage());
        }
    }

    /**
     * 由AI分析接口并决定最优用例数量
     */
    @PostMapping("/determine-count")
    @Operation(summary = "AI决定最优用例数量",
            description = "AI分析接口复杂度，自动计算最少需要多少个测试用例覆盖所有场景")
    public Result<Map<String, Object>> determineCount(@Valid @RequestBody AiGenerateDTO dto) {
        ApiDocument apiDoc = apiDocumentMapper.selectById(dto.getApiDocId());
        if (apiDoc == null) {
            return Result.fail(ResultCode.DATA_NOT_FOUND, "接口文档不存在");
        }

        com.test.platform.service.AiService aiService;
        try {
            aiService = aiServiceFactory.getAiService(dto.getModelCode());
        } catch (RuntimeException e) {
            return Result.fail(ResultCode.AI_GENERATE_FAIL, "AI服务不可用: " + e.getMessage());
        }

        // RAG上下文
        String ragContext = aiRagService.buildRagContext(apiDoc);

        int optimalCount = aiService.determineOptimalCount(apiDoc, ragContext);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("apiDocId", apiDoc.getId());
        result.put("apiName", apiDoc.getApiName());
        result.put("optimalCount", optimalCount);
        result.put("complexityAnalysis", "AI基于参数复杂度、业务风险、场景覆盖和历史数据综合分析，" +
                "建议生成" + optimalCount + "条用例来覆盖所有可能场景");

        log.info("AI决策用例数量: apiDocId={}, count={}", dto.getApiDocId(), optimalCount);
        return Result.success(result);
    }

    // ===================== 私有辅助方法 =====================

    /**
     * 打印解析后的结果详情(用于排查AI字段名不匹配问题)
     */
    private void logParsedResult(List<Map<String, Object>> cases, String source) {
        if (cases.isEmpty()) {
            log.warn("[{}] AI解析结果为空", source);
            return;
        }
        log.info("[{}] 解析到{}个用例对象", source, cases.size());
        for (int i = 0; i < cases.size(); i++) {
            Map<String, Object> cm = cases.get(i);
            log.info("[{}] 用例#{} 字段名列表: {}", source, i + 1, cm.keySet());
            // 检查关键字段是否存在
            boolean hasCaseName = cm.containsKey("caseName");
            boolean hasMethod = cm.containsKey("requestMethod");
            boolean hasUrl = cm.containsKey("requestUrl");
            log.info("[{}] 用例#{} 关键字段检查: caseName={}, requestMethod={}, requestUrl={}",
                    source, i + 1, hasCaseName, hasMethod, hasUrl);
            if (!hasCaseName || !hasMethod || !hasUrl) {
                log.warn("[{}] 用例#{} 缺少关键字段! 完整内容: {}", source, i + 1,
                        safeWriteJson(cm));
            }
        }
    }

    /**
     * 解析AI返回的JSON数组
     */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseAiResponse(String aiResponse) {
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            // 尝试清理Markdown标记
            String cleaned = aiResponse.trim();
            if (cleaned.startsWith("```json")) {
                cleaned = cleaned.substring(7);
            }
            if (cleaned.startsWith("```")) {
                cleaned = cleaned.substring(3);
            }
            if (cleaned.endsWith("```")) {
                cleaned = cleaned.substring(0, cleaned.length() - 3);
            }
            cleaned = cleaned.trim();

            // 找到JSON数组的起止位置
            int arrayStart = cleaned.indexOf('[');
            int arrayEnd = cleaned.lastIndexOf(']');
            if (arrayStart >= 0 && arrayEnd > arrayStart) {
                cleaned = cleaned.substring(arrayStart, arrayEnd + 1);
            }

            result = objectMapper.readValue(cleaned,
                    new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            log.error("解析AI响应JSON失败", e);
            // 尝试逐行解析
            try {
                String[] lines = aiResponse.split("\n");
                for (String line : lines) {
                    line = line.trim();
                    if (line.startsWith("{") && line.endsWith("}")) {
                        Map<String, Object> map = objectMapper.readValue(line,
                                new TypeReference<Map<String, Object>>() {});
                        result.add(map);
                    }
                }
            } catch (Exception ex) {
                log.error("逐行解析也失败", ex);
            }
        }
        return result;
    }

    /**
     * AI响应字段名标准化：将各种可能的AI输出键名映射为代码期望的标准键名
     * <p>解决AI模型可能返回中文键名、snake_case等变体的问题</p>
     */
    private List<Map<String, Object>> normalizeCaseMaps(List<Map<String, Object>> cases) {
        // 定义键名映射表：AI可能的输出 → 标准键名
        // key: 正则模式(小写), value: 标准键名
        Map<String, String> fieldMapping = new LinkedHashMap<>();
        // caseName - 用例名称
        fieldMapping.put("casename", "caseName");
        fieldMapping.put("case_name", "caseName");
        fieldMapping.put("testcase_name", "caseName");
        fieldMapping.put("testcasename", "caseName");
        fieldMapping.put("用例名称", "caseName");
        fieldMapping.put("用例名", "caseName");
        fieldMapping.put("测试用例名称", "caseName");
        fieldMapping.put("name", "caseName");
        fieldMapping.put("title", "caseName");
        // caseType - 用例类型
        fieldMapping.put("casetype", "caseType");
        fieldMapping.put("case_type", "caseType");
        fieldMapping.put("type", "caseType");
        fieldMapping.put("用例类型", "caseType");
        // priority - 优先级
        fieldMapping.put("优先级", "priority");
        // requestMethod - 请求方式
        fieldMapping.put("requestmethod", "requestMethod");
        fieldMapping.put("request_method", "requestMethod");
        fieldMapping.put("method", "requestMethod");
        fieldMapping.put("httpmethod", "requestMethod");
        fieldMapping.put("http_method", "requestMethod");
        fieldMapping.put("请求方式", "requestMethod");
        fieldMapping.put("请求方法", "requestMethod");
        // requestUrl - 请求路径
        fieldMapping.put("requesturl", "requestUrl");
        fieldMapping.put("request_url", "requestUrl");
        fieldMapping.put("url", "requestUrl");
        fieldMapping.put("path", "requestUrl");
        fieldMapping.put("api_path", "requestUrl");
        fieldMapping.put("apipath", "requestUrl");
        fieldMapping.put("请求路径", "requestUrl");
        fieldMapping.put("请求地址", "requestUrl");
        // requestHeaders - 请求头
        fieldMapping.put("requestheaders", "requestHeaders");
        fieldMapping.put("request_headers", "requestHeaders");
        fieldMapping.put("headers", "requestHeaders");
        fieldMapping.put("header", "requestHeaders");
        fieldMapping.put("请求头", "requestHeaders");
        // requestBody - 请求体
        fieldMapping.put("requestbody", "requestBody");
        fieldMapping.put("request_body", "requestBody");
        fieldMapping.put("body", "requestBody");
        fieldMapping.put("请求体", "requestBody");
        // requestParams - 请求参数
        fieldMapping.put("requestparams", "requestParams");
        fieldMapping.put("request_params", "requestParams");
        fieldMapping.put("params", "requestParams");
        fieldMapping.put("parameters", "requestParams");
        fieldMapping.put("queryparams", "requestParams");
        fieldMapping.put("query_params", "requestParams");
        fieldMapping.put("请求参数", "requestParams");
        // assertRules - 断言规则
        fieldMapping.put("assertrules", "assertRules");
        fieldMapping.put("assert_rules", "assertRules");
        fieldMapping.put("assertions", "assertRules");
        fieldMapping.put("checks", "assertRules");
        fieldMapping.put("断言规则", "assertRules");
        fieldMapping.put("断言", "assertRules");

        List<Map<String, Object>> normalized = new ArrayList<>();
        for (Map<String, Object> original : cases) {
            Map<String, Object> mapped = new LinkedHashMap<>();
            // 先复制所有原始键值对
            mapped.putAll(original);
            // 再将映射表中的变体键名映射到标准键名
            for (Map.Entry<String, String> mapping : fieldMapping.entrySet()) {
                String fromKey = findMatchingKey(original, mapping.getKey());
                if (fromKey != null && !mapped.containsKey(mapping.getValue())) {
                    mapped.put(mapping.getValue(), original.get(fromKey));
                }
            }
            normalized.add(mapped);
        }

        if (!cases.equals(normalized)) {
            log.info("字段名标准化: {} 个用例已映射", normalized.size());
        }
        return normalized;
    }

    /**
     * 在Map中查找匹配的键名（忽略大小写和空格）
     */
    private String findMatchingKey(Map<String, Object> map, String targetKey) {
        String normalized = targetKey.replaceAll("[\\s_]", "").toLowerCase();
        // 精确匹配优先
        if (map.containsKey(targetKey)) return targetKey;
        // 忽略大小写匹配
        for (String key : map.keySet()) {
            if (key.replaceAll("[\\s_]", "").equalsIgnoreCase(normalized)) {
                return key;
            }
        }
        return null;
    }

    /**
     * 校验AI生成的用例字段完整性
     * 对于缺失的caseName，自动根据用例类型和请求信息生成
     */
    private String validateCaseFields(Map<String, Object> caseMap) {
        // caseName校验：缺失时自动生成
        if (caseMap.get("caseName") == null || caseMap.get("caseName").toString().isBlank()) {
            String autoName = generateAutoCaseName(caseMap);
            if (autoName != null) {
                caseMap.put("caseName", autoName);
                log.info("自动生成用例名称: {}", autoName);
            } else {
                return "用例名称为空且无法自动生成";
            }
        }
        // requestMethod校验
        if (caseMap.get("requestMethod") == null || caseMap.get("requestMethod").toString().isBlank()) {
            return "请求方式为空";
        }
        // requestUrl校验
        if (caseMap.get("requestUrl") == null || caseMap.get("requestUrl").toString().isBlank()) {
            return "请求URL为空";
        }
        return null;
    }

    /**
     * 当AI未提供caseName时，根据已有字段自动生成
     */
    private String generateAutoCaseName(Map<String, Object> caseMap) {
        String method = caseMap.get("requestMethod") != null ? caseMap.get("requestMethod").toString() : "";
        String url = caseMap.get("requestUrl") != null ? caseMap.get("requestUrl").toString() : "";
        String caseType = caseMap.get("caseType") != null ? caseMap.get("caseType").toString() : "";

        // 从URL提取最后一段路径
        String pathSegment = "";
        if (!url.isBlank()) {
            String[] parts = url.replaceAll("[?#].*$", "").split("/");
            for (int i = parts.length - 1; i >= 0; i--) {
                String p = parts[i].trim();
                if (!p.isEmpty() && !p.startsWith("{")) {
                    pathSegment = p;
                    break;
                }
            }
            if (pathSegment.isEmpty()) {
                pathSegment = url.replaceAll("^https?://[^/]+/", "").replace("/", "_");
            }
        }

        // 将caseType映射为中文
        String typeLabel = switch (caseType.toLowerCase()) {
            case "positive" -> "正向";
            case "negative" -> "反向";
            case "boundary" -> "边界";
            case "exception" -> "异常";
            case "auth" -> "权限";
            case "dependency" -> "依赖";
            default -> caseType;
        };

        // 组合生成名称
        StringBuilder sb = new StringBuilder();
        if (!typeLabel.isEmpty()) {
            sb.append(typeLabel).append("-");
        }
        if (!pathSegment.isEmpty()) {
            sb.append(method.isEmpty() ? "" : method.toUpperCase() + "-").append(pathSegment);
        } else {
            sb.append("测试用例");
        }
        return sb.length() > 0 ? sb.toString() : null;
    }

    /**
     * 将AI生成的Map转换为TestCase实体
     */
    private TestCase buildTestCase(Map<String, Object> caseMap, ApiDocument apiDoc) {
        TestCase tc = new TestCase();
        tc.setCaseName((String) caseMap.get("caseName"));
        tc.setCaseType((String) caseMap.getOrDefault("caseType", "positive"));
        tc.setPriority((String) caseMap.getOrDefault("priority", "P1"));
        tc.setRequestMethod(String.valueOf(caseMap.getOrDefault("requestMethod", apiDoc.getRequestMethod())).toUpperCase());
        tc.setRequestUrl((String) caseMap.getOrDefault("requestUrl", apiDoc.getApiPath()));
        tc.setModuleName(apiDoc.getModuleName());

        // JSON字段处理
        Object headers = caseMap.get("requestHeaders");
        tc.setRequestHeaders(headers instanceof String ? (String) headers :
                (headers != null ? safeWriteJson(headers) : apiDoc.getRequestHeaders()));

        Object body = caseMap.get("requestBody");
        tc.setRequestBody(body instanceof String ? (String) body :
                (body != null ? safeWriteJson(body) : null));

        Object params = caseMap.get("requestParams");
        tc.setRequestParams(params instanceof String ? (String) params :
                (params != null ? safeWriteJson(params) : null));

        Object assertRules = caseMap.get("assertRules");
        tc.setAssertRules(assertRules instanceof String ? (String) assertRules :
                (assertRules != null ? safeWriteJson(assertRules) :
                        "[{\"type\":\"status\",\"expected\":200}]"));

        tc.setEnableFlag(1);
        tc.setRetryCount(0);
        tc.setTimeoutMs(30000L);
        return tc;
    }

    /**
     * 安全地将对象转为JSON字符串（不抛检查异常）
     */
    private String safeWriteJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.warn("JSON序列化失败: {}", e.getMessage());
            return String.valueOf(obj);
        }
    }

    /**
     * 公共方法：保存生成的用例到数据库（被generate和generateWithRag共用）
     */
    private Result<AiGenerateResultVO> saveGeneratedCases(List<Map<String, Object>> generatedCases,
                                                           ApiDocument apiDoc, boolean overwrite) {
        AiGenerateResultVO result = new AiGenerateResultVO();
        result.setGeneratedCount(generatedCases.size());
        result.setCases(new ArrayList<>());

        int savedCount = 0, failedCount = 0, skippedCount = 0;

        for (Map<String, Object> caseMap : generatedCases) {
            AiGenerateResultVO.GeneratedCase gc = new AiGenerateResultVO.GeneratedCase();
            String caseName = (String) caseMap.getOrDefault("caseName", "未命名用例");
            gc.setCaseName(caseName);
            gc.setCaseType((String) caseMap.get("caseType"));
            gc.setPriority((String) caseMap.get("priority"));

            try {
                String validationError = validateCaseFields(caseMap);
                if (validationError != null) {
                    gc.setStatus("FAIL");
                    gc.setErrorMsg(validationError);
                    result.getCases().add(gc);
                    failedCount++;
                    continue;
                }

                if (!overwrite) {
                    int existCount = testCaseMapper.countByCaseName(caseName);
                    if (existCount > 0) {
                        gc.setStatus("SKIP");
                        gc.setErrorMsg("用例名已存在，跳过");
                        result.getCases().add(gc);
                        skippedCount++;
                        continue;
                    }
                }

                TestCase tc = buildTestCase(caseMap, apiDoc);
                testCaseMapper.insert(tc);
                gc.setStatus("SAVED");
                result.getCases().add(gc);
                savedCount++;

            } catch (Exception e) {
                log.error("AI用例入库失败: {}", caseName, e);
                gc.setStatus("FAIL");
                gc.setErrorMsg("入库异常: " + e.getMessage());
                result.getCases().add(gc);
                failedCount++;
            }
        }

        result.setSavedCount(savedCount);
        result.setFailedCount(failedCount);
        result.setSkippedCount(skippedCount);
        return Result.success(result);
    }
}