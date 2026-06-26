package com.test.platform.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.test.platform.entity.ApiDocument;
import com.test.platform.service.AiServiceFactory;
import com.test.platform.service.FileParseService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.yaml.snakeyaml.Yaml;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 文件解析服务实现 - 混合解析策略
 * <ul>
 *   <li>OpenAPI/Swagger JSON (.json) → 程序化解析</li>
 *   <li>OpenAPI/Swagger YAML (.yaml/.yml) → 程序化解析</li>
 *   <li>Postman Collection (.json) → 程序化解析</li>
 *   <li>Excel (.xlsx/.xls) → 提取文本后AI解析</li>
 *   <li>HAR (.har) → 提取文本后AI解析</li>
 *   <li>文本/标记语言 (.txt/.md/.csv) → AI解析</li>
 *   <li>其他格式 → AI解析兜底</li>
 * </ul>
 */
@Slf4j
@Service
public class FileParseServiceImpl implements FileParseService {

    @Autowired
    private AiServiceFactory aiServiceFactory;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** OpenAPI/Swagger 特征关键词（用于JSON内容嗅探） */
    private static final Set<String> OPENAPI_KEYWORDS = Set.of("swagger", "openapi", "paths", "info");

    /** Postman Collection 特征关键词 */
    private static final Set<String> POSTMAN_KEYWORDS = Set.of("postman", "collection");

    @Override
    public List<ApiDocument> parse(MultipartFile file, String modelCode) {
        if (file.isEmpty()) {
            throw new RuntimeException("上传文件为空");
        }

        String originalFilename = file.getOriginalFilename();
        String extension = getFileExtension(originalFilename);
        log.info("文件解析开始: fileName={}, extension={}, size={}bytes",
                originalFilename, extension, file.getSize());

        try {
            byte[] content = file.getBytes();

            // ========== 1. OpenAPI/Swagger YAML ==========
            if ("yaml".equals(extension) || "yml".equals(extension)) {
                return parseOpenApiYaml(content);
            }

            // ========== 2. JSON文件：内容嗅探分发 ==========
            if ("json".equals(extension)) {
                return parseJsonBySniffing(content);
            }

            // ========== 3. Excel文件：提取文本后AI解析 ==========
            if ("xlsx".equals(extension) || "xls".equals(extension)) {
                return parseWithAi(extractExcelContent(content), modelCode, originalFilename);
            }

            // ========== 4. HAR文件：提取文本后AI解析 ==========
            if ("har".equals(extension)) {
                return parseWithAi(extractHarSummary(content), modelCode, originalFilename);
            }

            // ========== 5. 文本/标记语言/其他：AI解析兜底 ==========
            String textContent = new String(content, StandardCharsets.UTF_8);
            return parseWithAi(textContent, modelCode, originalFilename);

        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("文件解析失败: {}", originalFilename, e);
            throw new RuntimeException("文件解析失败: " + e.getMessage(), e);
        }
    }

    // ==================== 程序化解析器 ====================

    /**
     * JSON文件内容嗅探 — 自动识别OpenAPI / Postman，否则走AI
     */
    private List<ApiDocument> parseJsonBySniffing(byte[] content) throws Exception {
        String jsonStr = new String(content, StandardCharsets.UTF_8);
        String lowerJson = jsonStr.toLowerCase(Locale.ROOT);

        // 检测OpenAPI/Swagger特征
        long openApiHits = OPENAPI_KEYWORDS.stream().filter(lowerJson::contains).count();
        if (openApiHits >= 2) {
            log.info("JSON文件识别为 OpenAPI/Swagger 格式");
            Map<String, Object> doc = objectMapper.readValue(content,
                    new TypeReference<Map<String, Object>>() {});
            return parseOpenApiMap(doc);
        }

        // 检测Postman Collection特征
        long postmanHits = POSTMAN_KEYWORDS.stream().filter(lowerJson::contains).count();
        if (postmanHits >= 2) {
            log.info("JSON文件识别为 Postman Collection 格式");
            return parsePostmanCollection(content);
        }

        // 兜底走AI
        log.info("JSON文件格式未识别，走AI提取");
        return parseWithAi(jsonStr, null, null);
    }

    /**
     * 解析 OpenAPI/Swagger YAML
     */
    @SuppressWarnings("unchecked")
    private List<ApiDocument> parseOpenApiYaml(byte[] content) {
        try {
            Yaml yaml = new Yaml();
            Map<String, Object> doc = yaml.load(new InputStreamReader(
                    new ByteArrayInputStream(content), StandardCharsets.UTF_8));
            return parseOpenApiMap(doc);
        } catch (Exception e) {
            log.error("OpenAPI YAML解析失败", e);
            throw new RuntimeException("YAML文件解析失败，请确认文件为有效的OpenAPI/Swagger YAML格式");
        }
    }

    /**
     * 解析 OpenAPI Map (Swagger 2.0 / OpenAPI 3.x)
     */
    @SuppressWarnings("unchecked")
    private List<ApiDocument> parseOpenApiMap(Map<String, Object> openApiDoc) {
        List<ApiDocument> docs = new ArrayList<>();
        try {
            // 获取基础路径
            String basePath = "";
            if (openApiDoc.containsKey("host") && openApiDoc.containsKey("basePath")) {
                // Swagger 2.0
                basePath = (String) openApiDoc.getOrDefault("basePath", "");
                String host = (String) openApiDoc.getOrDefault("host", "");
                basePath = (host.startsWith("http") ? host : "http://" + host) + basePath;
            } else if (openApiDoc.containsKey("servers")) {
                // OpenAPI 3.x
                List<Map<String, Object>> servers = (List<Map<String, Object>>) openApiDoc.get("servers");
                if (servers != null && !servers.isEmpty()) {
                    basePath = (String) servers.get(0).getOrDefault("url", "");
                }
            }

            // 获取paths
            Map<String, Object> paths = (Map<String, Object>) openApiDoc.get("paths");
            if (paths == null) return docs;

            for (Map.Entry<String, Object> entry : paths.entrySet()) {
                String path = entry.getKey();
                Map<String, Object> methods = (Map<String, Object>) entry.getValue();
                if (methods == null) continue;

                for (String httpMethod : methods.keySet()) {
                    if ("parameters".equals(httpMethod) || "summary".equals(httpMethod)
                            || "description".equals(httpMethod) || "servers".equals(httpMethod)) {
                        continue;
                    }
                    String upperMethod = httpMethod.toUpperCase();
                    if (!Arrays.asList("GET", "POST", "PUT", "DELETE", "PATCH", "HEAD", "OPTIONS").contains(upperMethod)) {
                        continue;
                    }

                    Map<String, Object> methodDetail = (Map<String, Object>) methods.get(httpMethod);
                    if (methodDetail == null) continue;

                    ApiDocument doc = new ApiDocument();
                    doc.setApiName((String) methodDetail.getOrDefault("summary",
                            methodDetail.getOrDefault("operationId", upperMethod + " " + path)));
                    doc.setApiPath(basePath + path);
                    doc.setRequestMethod(upperMethod);
                    doc.setDescription((String) methodDetail.getOrDefault("description", ""));

                    // tags → moduleName
                    List<String> tags = (List<String>) methodDetail.get("tags");
                    if (tags != null && !tags.isEmpty()) {
                        doc.setModuleName(tags.get(0));
                    }

                    // 请求参数
                    List<Map<String, Object>> parameters = (List<Map<String, Object>>) methodDetail.get("parameters");
                    if (parameters != null) {
                        doc.setRequestParams(safeWriteJson(parameters));
                    }

                    // requestBody (OpenAPI 3.x)
                    Map<String, Object> requestBody = (Map<String, Object>) methodDetail.get("requestBody");
                    if (requestBody != null) {
                        doc.setRequestBody(safeWriteJson(requestBody));
                    }

                    // responses
                    Map<String, Object> responses = (Map<String, Object>) methodDetail.get("responses");
                    if (responses != null) {
                        for (String code : Arrays.asList("200", "201", "default")) {
                            Map<String, Object> resp = (Map<String, Object>) responses.get(code);
                            if (resp != null) {
                                doc.setResponseBody(safeWriteJson(resp));
                                break;
                            }
                        }
                    }

                    docs.add(doc);
                }
            }
        } catch (Exception e) {
            log.error("解析OpenAPI文档失败", e);
        }
        return docs;
    }

    /**
     * 解析 Postman Collection (v2 / v2.1)
     */
    @SuppressWarnings("unchecked")
    private List<ApiDocument> parsePostmanCollection(byte[] content) throws Exception {
        List<ApiDocument> docs = new ArrayList<>();
        Map<String, Object> collection = objectMapper.readValue(content,
                new TypeReference<Map<String, Object>>() {});

        Map<String, Object> info = (Map<String, Object>) collection.get("info");
        String collectionName = info != null ? (String) info.getOrDefault("name", "") : "";

        List<Map<String, Object>> items = (List<Map<String, Object>>) collection.get("item");
        if (items == null) return docs;

        flattenPostmanItems(items, collectionName, docs);
        return docs;
    }

    @SuppressWarnings("unchecked")
    private void flattenPostmanItems(List<Map<String, Object>> items, String parentModule,
                                      List<ApiDocument> docs) {
        for (Map<String, Object> item : items) {
            // 可能是文件夹(有item字段)
            if (item.containsKey("item")) {
                String folderName = (String) item.getOrDefault("name", parentModule);
                List<Map<String, Object>> subItems = (List<Map<String, Object>>) item.get("item");
                if (subItems != null) {
                    flattenPostmanItems(subItems, folderName, docs);
                }
                continue;
            }

            // 单个API请求
            Map<String, Object> request = (Map<String, Object>) item.get("request");
            if (request == null) continue;

            ApiDocument doc = new ApiDocument();
            doc.setApiName((String) item.getOrDefault("name", "未命名接口"));
            doc.setModuleName(parentModule);

            String method = (String) request.getOrDefault("method", "GET");
            doc.setRequestMethod(method.toUpperCase());

            // URL解析
            Object urlObj = request.get("url");
            if (urlObj instanceof String) {
                doc.setApiPath((String) urlObj);
            } else if (urlObj instanceof Map) {
                Map<String, Object> urlMap = (Map<String, Object>) urlObj;
                doc.setApiPath((String) urlMap.getOrDefault("raw", ""));
                // query参数
                List<Map<String, Object>> queryParams = (List<Map<String, Object>>) urlMap.get("query");
                if (queryParams != null && !queryParams.isEmpty()) {
                    doc.setRequestParams(safeWriteJson(queryParams));
                }
            }

            // 请求头
            List<Map<String, Object>> headers = (List<Map<String, Object>>) request.get("header");
            if (headers != null && !headers.isEmpty()) {
                Map<String, String> headerMap = new LinkedHashMap<>();
                for (Map<String, Object> h : headers) {
                    headerMap.put((String) h.getOrDefault("key", ""),
                            (String) h.getOrDefault("value", ""));
                }
                doc.setRequestHeaders(safeWriteJson(headerMap));
            }

            // 请求体
            Map<String, Object> body = (Map<String, Object>) request.get("body");
            if (body != null) {
                String mode = (String) body.getOrDefault("mode", "");
                Object rawBody = body.get(mode); // raw, urlencoded, formdata等
                if (rawBody != null) {
                    doc.setRequestBody(rawBody instanceof String ? (String) rawBody : safeWriteJson(rawBody));
                }
            }

            // 描述
            Map<String, Object> reqDesc = (Map<String, Object>) request.get("description");
            if (reqDesc != null) {
                doc.setDescription((String) reqDesc.getOrDefault("content", ""));
            }

            docs.add(doc);
        }
    }

    // ==================== AI提取模式 ====================

    /**
     * 借助AI从原始文本中提取API接口定义
     */
    private List<ApiDocument> parseWithAi(String rawContent, String modelCode, String fileName) {
        if (rawContent == null || rawContent.isBlank()) {
            throw new RuntimeException("文件内容为空，无法提取API信息");
        }

        // 内容过长时截断（保留前15000字符，足够AI理解）
        if (rawContent.length() > 15000) {
            log.warn("文件内容过长({}字符)，截取前15000字符进行AI提取", rawContent.length());
            rawContent = rawContent.substring(0, 15000) + "\n... (内容已截断)";
        }

        com.test.platform.service.AiService aiService = aiServiceFactory.getAiService(modelCode);
        String aiResult = aiService.extractApiDocs(rawContent);

        return parseAiExtractedResult(aiResult);
    }

    /**
     * 解析AI返回的JSON数组为ApiDocument列表
     */
    @SuppressWarnings("unchecked")
    private List<ApiDocument> parseAiExtractedResult(String aiResponse) {
        List<ApiDocument> docs = new ArrayList<>();
        try {
            String cleaned = aiResponse.trim();
            // 清理Markdown标记
            if (cleaned.startsWith("```json")) cleaned = cleaned.substring(7);
            if (cleaned.startsWith("```")) cleaned = cleaned.substring(3);
            if (cleaned.endsWith("```")) cleaned = cleaned.substring(0, cleaned.length() - 3);
            cleaned = cleaned.trim();

            // 定位JSON数组
            int arrayStart = cleaned.indexOf('[');
            int arrayEnd = cleaned.lastIndexOf(']');
            if (arrayStart >= 0 && arrayEnd > arrayStart) {
                cleaned = cleaned.substring(arrayStart, arrayEnd + 1);
            }

            List<Map<String, Object>> apiList = objectMapper.readValue(cleaned,
                    new TypeReference<List<Map<String, Object>>>() {});

            for (Map<String, Object> api : apiList) {
                ApiDocument doc = new ApiDocument();
                doc.setApiName((String) api.getOrDefault("apiName", "未命名接口"));
                doc.setApiPath((String) api.getOrDefault("apiPath", "/"));
                doc.setRequestMethod(String.valueOf(
                        api.getOrDefault("requestMethod", "GET")).toUpperCase());
                doc.setDescription((String) api.getOrDefault("description", ""));
                doc.setModuleName((String) api.getOrDefault("moduleName", ""));

                // JSON字段安全转换
                Object headers = api.get("requestHeaders");
                doc.setRequestHeaders(headers instanceof String ? (String) headers :
                        (headers != null ? safeWriteJson(headers) : null));

                Object params = api.get("requestParams");
                doc.setRequestParams(params instanceof String ? (String) params :
                        (params != null ? safeWriteJson(params) : null));

                Object body = api.get("requestBody");
                doc.setRequestBody(body instanceof String ? (String) body :
                        (body != null ? safeWriteJson(body) : null));

                Object respBody = api.get("responseBody");
                doc.setResponseBody(respBody instanceof String ? (String) respBody :
                        (respBody != null ? safeWriteJson(respBody) : null));

                docs.add(doc);
            }
        } catch (Exception e) {
            log.error("解析AI提取的API结果失败", e);
            throw new RuntimeException("AI返回的API格式无法解析，请重试: " + e.getMessage());
        }
        return docs;
    }

    // ==================== 文件内容提取工具 ====================

    /**
     * 提取Excel文件内容为文本表格
     */
    private String extractExcelContent(byte[] content) {
        StringBuilder sb = new StringBuilder();
        try {
            EasyExcel.read(new ByteArrayInputStream(content), new AnalysisEventListener<Map<Integer, String>>() {
                @Override
                public void invoke(Map<Integer, String> row, AnalysisContext context) {
                    String line = row.values().stream()
                            .filter(Objects::nonNull)
                            .collect(Collectors.joining(" | "));
                    if (!line.isBlank()) {
                        sb.append(line).append("\n");
                    }
                }

                @Override
                public void doAfterAllAnalysed(AnalysisContext context) {
                    // no-op
                }
            }).sheet().doRead();
        } catch (Exception e) {
            log.error("Excel读取失败", e);
            throw new RuntimeException("Excel文件读取失败: " + e.getMessage());
        }
        return sb.toString();
    }

    /**
     * 提取HAR文件摘要（只保留关键请求信息）
     */
    @SuppressWarnings("unchecked")
    private String extractHarSummary(byte[] content) {
        try {
            Map<String, Object> har = objectMapper.readValue(content,
                    new TypeReference<Map<String, Object>>() {});
            Map<String, Object> log = (Map<String, Object>) har.get("log");
            if (log == null) return new String(content, StandardCharsets.UTF_8);

            List<Map<String, Object>> entries = (List<Map<String, Object>>) log.get("entries");
            if (entries == null) return new String(content, StandardCharsets.UTF_8);

            StringBuilder sb = new StringBuilder();
            sb.append("HAR文件 - HTTP请求摘要:\n");
            for (Map<String, Object> entry : entries) {
                Map<String, Object> request = (Map<String, Object>) entry.get("request");
                if (request == null) continue;
                sb.append(String.format("- %s %s\n",
                        request.getOrDefault("method", "GET"),
                        request.getOrDefault("url", "/")));
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("HAR解析失败，使用原始内容", e);
            return new String(content, StandardCharsets.UTF_8);
        }
    }

    // ==================== 通用工具方法 ====================

    /**
     * 安全JSON序列化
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
     * 获取文件扩展名（小写）
     */
    private String getFileExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}
