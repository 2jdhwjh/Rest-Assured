package com.test.platform.service.impl;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.test.platform.common.Constants;
import com.test.platform.entity.ApiDocument;
import com.test.platform.entity.AiModelConfig;
import com.test.platform.mapper.AiModelConfigMapper;
import com.test.platform.service.AiService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 豆包(Doubao)大模型实现
 */
@Slf4j
@Service
public class DoubaoAiServiceImpl implements AiService {

    @Autowired
    private AiModelConfigMapper aiModelConfigMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String getModelCode() {
        return Constants.MODEL_DOUBAO;
    }

    @Override
    public String generateTestCases(ApiDocument apiDoc, int count) {
        int adjustedCount = adjustCount(apiDoc, count);
        String prompt = buildPrompt(apiDoc, adjustedCount);
        return callAiApi(prompt);
    }

    @Override
    public String generateTestCasesWithRag(ApiDocument apiDoc, String ragContext, int count) {
        // 如果 count=-1，先由AI决定最优数量
        if (count <= 0) {
            count = determineOptimalCount(apiDoc, ragContext);
            log.info("AI自动决定用例数量: {}", count);
        }
        int adjustedCount = adjustCount(apiDoc, count);
        String prompt = buildRagPrompt(apiDoc, ragContext, adjustedCount);
        return callAiApi(prompt);
    }

    @Override
    public int determineOptimalCount(ApiDocument apiDoc, String ragContext) {
        String prompt = buildCountDecisionPrompt(apiDoc, ragContext);
        String response = callAiApi(prompt);
        return parseCountFromResponse(response);
    }

    @Override
    public String evaluateExecutionResults(ApiDocument apiDoc, List<Map<String, Object>> executionResults) {
        String prompt = buildEvaluationPrompt(apiDoc, executionResults);
        return callAiApi(prompt);
    }

    @Override
    public String extractApiDocs(String rawContent) {
        String prompt = buildExtractApiPrompt(rawContent);
        return callAiApi(prompt);
    }

    /**
     * 通用AI API调用
     */
    private String callAiApi(String prompt) {
        AiModelConfig config = aiModelConfigMapper.selectByModelCode(Constants.MODEL_DOUBAO);
        if (config == null) {
            throw new RuntimeException("豆包模型配置不存在");
        }

        // 从modelParams中读取模型名称，默认使用doubao-1-5-lite-32k-250115
        String modelName = readModelName(config.getModelParams(), "doubao-1-5-lite-32k-250115");

        // 使用ObjectMapper安全构建JSON请求体
        String requestBody = buildRequestBody(modelName, prompt);
        log.debug("豆包请求体: {}", requestBody.length() > 500 ? requestBody.substring(0, 500) + "..." : requestBody);

        try {
            HttpResponse response = HttpRequest.post(config.getApiUrl())
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + config.getApiKey())
                    .body(requestBody)
                    .timeout(120000)
                    .execute();

            log.info("豆包API响应状态: {}", response.getStatus());
            if (response.getStatus() == 200) {
                String body = response.body();
                log.debug("豆包API响应体: {}", body.length() > 500 ? body.substring(0, 500) + "..." : body);
                return extractContent(body);
            } else {
                log.error("豆包API调用失败: status={}, body={}", response.getStatus(), response.body());
                throw new RuntimeException("豆包API调用失败: HTTP " + response.getStatus() + ", 响应: " + response.body());
            }
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("豆包API调用异常", e);
            throw new RuntimeException("豆包API调用异常: " + e.getMessage());
        }
    }

    /**
     * 使用ObjectMapper安全构建JSON请求体（避免手动拼接导致畸形JSON）
     */
    private String buildRequestBody(String modelName, String prompt) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", modelName);

            Map<String, String> message = new LinkedHashMap<>();
            message.put("role", "user");
            message.put("content", prompt);
            body.put("messages", Collections.singletonList(message));

            body.put("temperature", 0.7);
            body.put("max_tokens", 4096);

            return objectMapper.writeValueAsString(body);
        } catch (Exception e) {
            throw new RuntimeException("构建豆包请求体失败", e);
        }
    }

    /**
     * 从modelParams JSON中读取实际模型名称
     */
    @SuppressWarnings("unchecked")
    private String readModelName(String modelParams, String defaultName) {
        if (modelParams == null || modelParams.isBlank()) {
            return defaultName;
        }
        try {
            Map<String, Object> params = objectMapper.readValue(modelParams, Map.class);
            Object modelName = params.get("model_name");
            if (modelName != null && !modelName.toString().isBlank()) {
                return modelName.toString();
            }
            // 兼容: 直接放模型名
            Object model = params.get("model");
            if (model != null && !model.toString().isBlank()) {
                return model.toString();
            }
        } catch (Exception e) {
            log.warn("解析modelParams失败，使用默认模型名: {}", defaultName);
        }
        return defaultName;
    }

    /**
     * 从豆包响应中提取生成的文本内容
     */
    @SuppressWarnings("unchecked")
    private String extractContent(String responseBody) {
        try {
            Map<String, Object> respMap = objectMapper.readValue(responseBody, Map.class);
            List<Map<String, Object>> choices = (List<Map<String, Object>>) respMap.get("choices");
            if (choices != null && !choices.isEmpty()) {
                Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
                if (message != null) {
                    Object content = message.get("content");
                    if (content != null) {
                        return content.toString();
                    }
                }
            }
            // 兼容：直接返回原始响应
            log.warn("无法从豆包响应中解析content，返回原始响应");
        } catch (Exception e) {
            log.error("解析豆包响应JSON失败，尝试简单提取", e);
            // 回退：简单字符串提取
            int contentStart = responseBody.indexOf("\"content\":\"");
            if (contentStart >= 0) {
                int contentBegin = contentStart + 11;
                int contentEnd = responseBody.indexOf("\"", contentBegin);
                if (contentEnd > contentBegin) {
                    return responseBody.substring(contentBegin, contentEnd)
                            .replace("\\n", "\n").replace("\\\"", "\"");
                }
            }
        }
        return responseBody;
    }

    /**
     * 构建专业测试用例生成Prompt
     * <p>泛用版·场景驱动：先基于responseBody数组逐场景生成基线用例，再补充扩展用例</p>
     */
    private String buildPrompt(ApiDocument apiDoc, int count) {
        return String.format(
                "你是一个专业的API测试工程师。请根据以下接口信息，生成%d个测试用例。\n" +
                "\n" +
                "接口信息:\n" +
                "- 接口名称: %s\n" +
                "- 请求路径: %s\n" +
                "- 请求方式: %s\n" +
                "- 请求参数: %s\n" +
                "- 请求体: %s\n" +
                "- 响应场景列表(JSON数组，每个元素是一个完整的请求→响应场景): %s\n" +
                "\n" +
                "===== 【场景驱动生成——基线覆盖(最高优先级)】=====\n" +
                "1. 上面「响应场景列表」是一个JSON数组，每个元素包含:\n" +
                "   scenario(场景描述), httpStatus(状态码), request(触发请求), response(响应体)\n" +
                "2. 【强制】你必须为该数组中的每一个场景生成至少1条测试用例，不得遗漏:\n" +
                "   - 用例requestBody = 该场景request字段的JSON内容(100%%逐字复制，一字不改)\n" +
                "   - 用例assertRules必须基于该场景的response字段构建:\n" +
                "     * status断言: expected = 该场景的httpStatus值\n" +
                "     * jsonPath code断言: path=\"$.code\", expected=该场景response.code的值(逐字抄录)\n" +
                "     * jsonPath msg断言: path=\"$.msg\", expected或matchContains=该场景response.msg的值(逐字抄录)\n" +
                "   - 用例caseName: 格式\"[场景描述]-具体说明\"，如场景是\"密码错误\"→\"反向-密码错误时提示错误\"\n" +
                "   - 用例caseType: 成功场景→positive, 失败/错误场景→negative\n" +
                "3. 场景覆盖自检: 数组共N个场景 → 你至少输出N条用例逐一映射，严禁跳过或合并\n" +
                "\n" +
                "===== 补充用例——基线覆盖完成后的扩展(剩余配额) =====\n" +
                "4. 在完成所有文档场景的逐一覆盖后，用剩余配额补充以下类型:\n" +
                "   - boundary(边界): 基于文档参数类型/约束补充临界值(空字符串、超长、0、负数等)\n" +
                "   - auth(权限): 鉴权失败/过期token/无权限等\n" +
                "   - dependency(依赖): 参数间联动约束、上下游数据依赖\n" +
                "   - exception(异常): 缺少必填参数、参数类型错误\n" +
                "5. 补充用例仍必须基于文档参数定义，不得编造文档不存在的字段或功能\n" +
                "6. 每个边界/异常用例只修改一个参数，其余保持文档正确值\n" +
                "\n" +
                "===== 【数据来源铁律】=====\n" +
                "7. 只能使用上面接口信息中的数据，不得用训练数据的\"常识\"\n" +
                "8. 断言msg/code必须从对应场景response中逐字抄录，严禁改写、缩写、翻译\n" +
                "9. 禁止编造文档不存在的字段名、错误消息、状态码、业务功能(如锁定、限流)\n" +
                "\n" +
                "===== 输出前强制自检(逐条核对) =====\n" +
                "10. 数场景: 响应场景列表有几个元素? 你输出的用例是否逐一覆盖了每一个?\n" +
                "11. 核断言: 每个msg/code能否在对应场景response中逐字找到? 找不到→删除重写\n" +
                "12. 核状态码: 每个status断言值与对应场景httpStatus一致? 不一致→删除重写\n" +
                "13. 核编造: 有没有文档未提及的字段/消息/功能? 有→删除\n" +
                "\n" +
                "===== 字段格式规范 =====\n" +
                "14. 返回严格JSON数组，不要Markdown标记，不要说明文字\n" +
                "15. 每个用例对象必须包含以下英文字段名(区分大小写):\n" +
                "   - caseName, caseType, priority, requestMethod, requestUrl\n" +
                "   - requestHeaders, requestBody, requestParams, assertRules\n" +
                "16. caseType可选值: positive / negative / boundary / exception / auth / dependency\n" +
                "17. priority可选值: P0 / P1 / P2 / P3\n" +
                "18. assertRules格式(JSON数组字符串):\n" +
                "    - status: {\"type\":\"status\",\"expected\":200}\n" +
                "    - jsonPath精确: {\"type\":\"jsonPath\",\"path\":\"$.code\",\"expected\":\"文档中的值\"}\n" +
                "    - jsonPath包含: {\"type\":\"jsonPath\",\"path\":\"$.msg\",\"matchContains\":\"关键字\"}\n" +
                "    - jsonPath正则: {\"type\":\"jsonPath\",\"path\":\"$.data.token\",\"matchRegex\":\"正则\"}\n" +
                "19. assertRules内正则反斜杠双写转义\n" +
                "20. 必须使用英文字段名，禁止中文键名\n" +
                "21. 直接输出纯JSON数组即可，无需示例，但格式必须如下（字段值必须替换为文档实际值）:\n" +
                "[{\"caseName\":\"正向-使用正确参数验证正常返回\",\"caseType\":\"positive\",\"priority\":\"P0\",\"requestMethod\":\"POST\",\"requestUrl\":\"/api/xxx\",\"requestHeaders\":\"{\\\"Content-Type\\\":\\\"application/json\\\"}\",\"requestBody\":\"{\\\"field\\\":\\\"value_from_doc\\\"}\",\"requestParams\":\"{}\",\"assertRules\":\"[{\\\\\\\"type\\\\\\\":\\\\\\\"status\\\\\\\",\\\\\\\"expected\\\\\\\":200},{\\\\\\\"type\\\\\\\":\\\\\\\"jsonPath\\\\\\\",\\\\\\\"path\\\\\\\":\\\\\\\"$.code\\\\\\\",\\\\\\\"expected\\\\\\\":\\\\\\\"0\\\\\\\"}]\"}]",
                count, apiDoc.getApiName(), apiDoc.getApiPath(), apiDoc.getRequestMethod(),
                apiDoc.getRequestParams() != null ? apiDoc.getRequestParams() : "无",
                apiDoc.getRequestBody() != null ? apiDoc.getRequestBody() : "无",
                apiDoc.getResponseBody() != null ? apiDoc.getResponseBody() : "无");
    }

    /**
     * 构建RAG增强版Prompt - 融合知识库上下文
     * <p>泛用版·场景驱动：先基于responseBody数组逐场景生成基线用例，再融合知识库补充扩展用例</p>
     */
    private String buildRagPrompt(ApiDocument apiDoc, String ragContext, int count) {
        return String.format(
                "你是一个专业的API测试工程师。请根据以下接口信息和知识库参考，生成%d个高质量测试用例。\n" +
                "\n" +
                "接口信息:\n" +
                "- 接口名称: %s\n" +
                "- 请求路径: %s\n" +
                "- 请求方式: %s\n" +
                "- 请求参数: %s\n" +
                "- 请求体: %s\n" +
                "- 响应场景列表(JSON数组，每个元素是一个完整的请求→响应场景): %s\n" +
                "\n" +
                "%s\n" +  // RAG知识上下文
                "\n" +
                "===== 【场景驱动生成——基线覆盖(最高优先级)】=====\n" +
                "1. 上面「响应场景列表」是一个JSON数组，每个元素包含:\n" +
                "   scenario(场景描述), httpStatus(状态码), request(触发请求), response(响应体)\n" +
                "2. 【强制】你必须为该数组中的每一个场景生成至少1条测试用例，不得遗漏:\n" +
                "   - 用例requestBody = 该场景request字段的JSON内容(100%%逐字复制，一字不改)\n" +
                "   - 用例assertRules必须基于该场景的response字段构建:\n" +
                "     * status断言: expected = 该场景的httpStatus值\n" +
                "     * jsonPath code断言: path=\"$.code\", expected=该场景response.code的值(逐字抄录)\n" +
                "     * jsonPath msg断言: path=\"$.msg\", expected或matchContains=该场景response.msg的值(逐字抄录)\n" +
                "   - 用例caseName: 格式\"[场景描述]-具体说明\"，如场景是\"密码错误\"→\"反向-密码错误时提示错误\"\n" +
                "   - 用例caseType: 成功场景→positive, 失败/错误场景→negative\n" +
                "3. 场景覆盖自检: 数组共N个场景 → 你至少输出N条用例逐一映射，严禁跳过或合并\n" +
                "\n" +
                "===== 补充用例——基线覆盖完成后的扩展(剩余配额) =====\n" +
                "4. 在完成所有文档场景的逐一覆盖后，用剩余配额补充以下类型:\n" +
                "   - boundary(边界): 基于文档参数类型/约束补充临界值(空字符串、超长、0、负数等)\n" +
                "   - auth(权限): 鉴权失败/过期token/无权限等\n" +
                "   - dependency(依赖): 参数间联动约束、上下游数据依赖\n" +
                "   - exception(异常): 缺少必填参数、参数类型错误\n" +
                "5. 补充用例仍必须基于文档参数定义，不得编造文档不存在的字段或功能\n" +
                "6. 每个边界/异常用例只修改一个参数，其余保持文档正确值\n" +
                "7. 参考知识库中的历史优质用例模板，保持测试风格一致\n" +
                "8. 参考历史执行模式设计断言规则\n" +
                "\n" +
                "===== 【数据来源铁律】=====\n" +
                "9. 只能使用上面接口信息中的数据，不得用训练数据的\"常识\"\n" +
                "10. 断言msg/code必须从对应场景response中逐字抄录，严禁改写、缩写、翻译\n" +
                "11. 禁止编造文档不存在的字段名、错误消息、状态码、业务功能(如锁定、限流)\n" +
                "\n" +
                "===== 输出前强制自检(逐条核对) =====\n" +
                "12. 数场景: 响应场景列表有几个元素? 你输出的用例是否逐一覆盖了每一个?\n" +
                "13. 核断言: 每个msg/code能否在对应场景response中逐字找到? 找不到→删除重写\n" +
                "14. 核状态码: 每个status断言值与对应场景httpStatus一致? 不一致→删除重写\n" +
                "15. 核编造: 有没有文档未提及的字段/消息/功能? 有→删除\n" +
                "\n" +
                "===== 字段格式规范 =====\n" +
                "16. 返回严格JSON数组，不要Markdown标记，不要说明文字\n" +
                "17. 每个用例对象必须包含以下英文字段名(区分大小写):\n" +
                "   - caseName, caseType, priority, requestMethod, requestUrl\n" +
                "   - requestHeaders, requestBody, requestParams, assertRules\n" +
                "18. caseType可选值: positive / negative / boundary / exception / auth / dependency\n" +
                "19. priority可选值: P0 / P1 / P2 / P3\n" +
                "20. assertRules格式(JSON数组字符串):\n" +
                "    - status: {\"type\":\"status\",\"expected\":200}\n" +
                "    - jsonPath精确: {\"type\":\"jsonPath\",\"path\":\"$.code\",\"expected\":\"文档中的值\"}\n" +
                "    - jsonPath包含: {\"type\":\"jsonPath\",\"path\":\"$.msg\",\"matchContains\":\"关键字\"}\n" +
                "    - jsonPath正则: {\"type\":\"jsonPath\",\"path\":\"$.data.token\",\"matchRegex\":\"正则\"}\n" +
                "21. assertRules内正则反斜杠双写转义\n" +
                "22. 必须使用英文字段名，禁止中文键名\n" +
                "23. 直接输出纯JSON数组即可，无需示例，但格式必须如下（字段值必须替换为文档实际值）:\n" +
                "[{\"caseName\":\"正向-使用正确参数验证正常返回\",\"caseType\":\"positive\",\"priority\":\"P0\",\"requestMethod\":\"POST\",\"requestUrl\":\"/api/xxx\",\"requestHeaders\":\"{\\\"Content-Type\\\":\\\"application/json\\\"}\",\"requestBody\":\"{\\\"field\\\":\\\"value_from_doc\\\"}\",\"requestParams\":\"{}\",\"assertRules\":\"[{\\\\\\\"type\\\\\\\":\\\\\\\"status\\\\\\\",\\\\\\\"expected\\\\\\\":200},{\\\\\\\"type\\\\\\\":\\\\\\\"jsonPath\\\\\\\",\\\\\\\"path\\\\\\\":\\\\\\\"$.code\\\\\\\",\\\\\\\"expected\\\\\\\":\\\\\\\"0\\\\\\\"}]\"}]",
                count, apiDoc.getApiName(), apiDoc.getApiPath(), apiDoc.getRequestMethod(),
                safeStr(apiDoc.getRequestParams()), safeStr(apiDoc.getRequestBody()),
                safeStr(apiDoc.getResponseBody()), ragContext, count, count);
    }

    /**
     * 构建用例数量自动决策Prompt
     */
    private String buildCountDecisionPrompt(ApiDocument apiDoc, String ragContext) {
        return String.format(
                "你是一个资深的测试架构师。请分析以下API接口，决定最少需要多少个测试用例才能覆盖所有可能的风险场景。\n" +
                "\n" +
                "接口信息:\n" +
                "- 接口名称: %s\n" +
                "- 请求路径: %s\n" +
                "- 请求方式: %s\n" +
                "- 请求参数: %s\n" +
                "- 请求体: %s\n" +
                "- 响应体示例: %s\n" +
                "\n" +
                "%s\n" +
                "\n" +
                "分析维度:\n" +
                "1. 参数复杂度：必填参数数量、可选参数数量、参数类型多样性\n" +
                "2. 业务风险：接口重要性、数据敏感度、失败影响范围\n" +
                "3. 场景覆盖：正向/反向/边界/异常/权限/依赖各场景\n" +
                "4. 历史数据：参考知识库中同类接口的用例数量\n" +
                "\n" +
                "请只返回一个数字（整数），表示最优用例数量。不要包含任何其他文字。\n" +
                "示例输出格式: 6",
                apiDoc.getApiName(), apiDoc.getApiPath(), apiDoc.getRequestMethod(),
                safeStr(apiDoc.getRequestParams()), safeStr(apiDoc.getRequestBody()),
                safeStr(apiDoc.getResponseBody()), ragContext != null ? ragContext : "");
    }

    /**
     * 从AI响应中解析用例数量
     */
    private int parseCountFromResponse(String response) {
        try {
            String cleaned = response.trim().replaceAll("[^0-9]", "");
            if (!cleaned.isEmpty()) {
                int count = Integer.parseInt(cleaned);
                return Math.max(3, Math.min(count, 20));
            }
        } catch (Exception e) {
            log.warn("解析AI返回的用例数量失败: {}", response);
        }
        return 6;
    }

    /**
     * 构建AI执行结果评估Prompt - 语义级质量评估
     */
    private String buildEvaluationPrompt(ApiDocument apiDoc, List<Map<String, Object>> executionResults) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(
                "你是一个资深的API测试质量评估专家。请基于以下接口的预期行为，评估测试执行结果的真实质量。\n" +
                "\n" +
                "## 被测接口信息\n" +
                "- 接口名称: %s\n" +
                "- 请求路径: %s\n" +
                "- 请求方式: %s\n" +
                "- 预期正常响应体示例: %s\n" +
                "\n" +
                "## 测试执行结果\n",
                apiDoc.getApiName(), apiDoc.getApiPath(), apiDoc.getRequestMethod(),
                safeStr(apiDoc.getResponseBody())));

        for (int i = 0; i < executionResults.size(); i++) {
            Map<String, Object> r = executionResults.get(i);
            sb.append(String.format("\n### 用例%d\n", i + 1));
            sb.append(String.format("- 用例名称: %s\n", r.getOrDefault("caseName", "未知")));
            sb.append(String.format("- 用例类型: %s\n", r.getOrDefault("caseType", "未知")));
            sb.append(String.format("- 请求: %s %s\n",
                    r.getOrDefault("requestMethod", "GET"),
                    r.getOrDefault("requestUrl", "/")));
            sb.append(String.format("- 请求体: %s\n",
                    truncateForPrompt(String.valueOf(r.getOrDefault("requestBody", "")), 300)));
            sb.append(String.format("- 响应状态码: %s\n", r.getOrDefault("responseStatusCode", "N/A")));
            sb.append(String.format("- 响应体: %s\n",
                    truncateForPrompt(String.valueOf(r.getOrDefault("responseBody", "")), 500)));
            sb.append(String.format("- 规则断言: %s\n", r.getOrDefault("assertResults", "无")));
            sb.append(String.format("- 规则判定: %s\n", r.getOrDefault("ruleStatus", "UNKNOWN")));
            if (r.get("exceptionStack") != null && !String.valueOf(r.get("exceptionStack")).isBlank()) {
                sb.append(String.format("- 异常: %s\n",
                        truncateForPrompt(String.valueOf(r.get("exceptionStack")), 300)));
            }
        }

        sb.append("\n## 评估要求\n");
        sb.append("请从以下维度逐条评估每个用例，返回严格JSON格式:\n");
        sb.append("1. 业务正确性: 响应数据是否符合接口的业务语义\n");
        sb.append("2. 假阳性检测: 状态码200但实际数据错误/缺失\n");
        sb.append("3. 假阴性检测: 状态码非200但实际是测试设计预期(如反向用例应返回400)\n");
        sb.append("4. 断言合理性: 断言规则是否合理覆盖了关键验证点\n");
        sb.append("5. 总体评分: 0-100分综合质量评分\n");
        sb.append("\n");
        sb.append("返回JSON格式示例:\n");
        sb.append("[{\"caseIndex\":0,\"caseName\":\"用例名\",\"ruleStatus\":\"PASS\",");
        sb.append("\"aiStatus\":\"TRUE_PASS\",\"businessCorrect\":true,");
        sb.append("\"falsePositive\":false,\"falseNegative\":false,");
        sb.append("\"qualityScore\":85,\"comment\":\"评估说明\"}]\n");
        sb.append("\n字段说明:\n");
        sb.append("- ruleStatus: 规则引擎判定(原样保留)\n");
        sb.append("- aiStatus: AI最终判定 TRUE_PASS/TRUE_FAIL/FALSE_PASS(假阳性)/FALSE_FAIL(假阴性)\n");
        sb.append("- qualityScore: 0-100质量评分\n");
        sb.append("- comment: 评估说明\n");
        sb.append("\n直接返回JSON数组，不要包含Markdown标记或说明文字。");

        return sb.toString();
    }

    /**
     * 构建API接口提取Prompt - 从任意内容中提取API定义
     * <p>泛用版：完整提取所有请求/响应场景、参数约束，确保后续AI生成用例有足够数据</p>
     */
    private String buildExtractApiPrompt(String rawContent) {
        return String.format(
                "你是一个专业的API接口分析专家。请从以下内容中识别并提取所有API接口定义。\n" +
                "\n" +
                "内容如下:\n" +
                "%s\n" +
                "\n" +
                "===== 提取要求 =====\n" +
                "1. 提取所有能找到的API接口信息，不要遗漏\n" +
                "2. 返回严格JSON数组格式，不要包含Markdown标记\n" +
                "3. 每个接口对象字段:\n" +
                "   - apiName: 接口名称/功能描述\n" +
                "   - apiPath: 请求路径\n" +
                "   - requestMethod: 请求方式(GET/POST/PUT/DELETE/PATCH)\n" +
                "   - requestHeaders: 请求头(JSON对象格式，如{\"Content-Type\":\"application/json\"})\n" +
                "   - requestParams: 请求参数(JSON对象格式，包含query参数和字段约束说明)\n" +
                "   - requestBody: 请求体示例(JSON对象格式，若文档有正确/错误多组示例，以JSON数组给出)\n" +
                "   - responseBody: 所有响应场景(JSON数组)，每个场景包含:\n" +
                "       * scenario: 场景描述(如\"成功\"、\"用户名为空\"、\"密码错误\"等)\n" +
                "       * httpStatus: HTTP状态码(数字)\n" +
                "       * request: 触发该场景的请求参数(JSON对象)\n" +
                "       * response: 对应的响应体(JSON对象，字段名和值须原样抄录)\n" +
                "   - description: 接口详细描述，务必包含文档中的\"重要提示\"、\"注意事项\"、正确的凭证/参数值等关键信息\n" +
                "   - moduleName: 所属模块/分组名称\n" +
                "4. 【关键】responseBody必须包含文档中出现的每一个响应场景(成功+所有失败)，一条不漏\n" +
                "5. 【关键】响应体中的msg、code等字段值必须从文档原样逐字抄录，不得改写\n" +
                "6. 对于无法确定的字段使用合理的默认值或留空字符串\n" +
                "7. 直接返回JSON数组，不带任何说明文字",
                rawContent);
    }

    // ==================== 通用辅助方法 ====================

    /**
     * 安全获取字符串，null时返回"无"
     */
    private String safeStr(String value) {
        return value != null && !value.isBlank() ? value : "无";
    }

    /**
     * 截断字符串用于Prompt（避免token超限）
     */
    private String truncateForPrompt(String text, int maxLen) {
        if (text == null || text.isBlank()) return "无";
        return text.length() > maxLen ? text.substring(0, maxLen) + "...(截断)" : text;
    }

    /**
     * 统计responseBody JSON数组中的场景数量
     */
    private int countScenarios(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) return 0;
        try {
            List<?> list = objectMapper.readValue(responseBody, List.class);
            return list.size();
        } catch (Exception e) {
            log.debug("responseBody非JSON数组格式，无法统计场景数: {}", e.getMessage());
            return 0;
        }
    }

    /**
     * 动态调整用例数量：确保至少覆盖所有已提取的响应场景 + 补充用例
     */
    private int adjustCount(ApiDocument apiDoc, int requestedCount) {
        int scenarioCount = countScenarios(apiDoc.getResponseBody());
        if (scenarioCount <= 0) return requestedCount;
        // 每个场景至少1条 + 至少3条补充(边界/权限/依赖)
        int minCount = scenarioCount + 3;
        if (requestedCount < minCount) {
            log.info("用例数量自动调整: 请求{}个 → {}个 (响应场景{}个 + 至少3条补充)",
                     requestedCount, minCount, scenarioCount);
            return minCount;
        }
        return requestedCount;
    }
}