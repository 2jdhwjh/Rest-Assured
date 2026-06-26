package com.test.platform.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.test.platform.common.Result;
import com.test.platform.entity.ApiDocument;
import com.test.platform.mapper.ApiDocumentMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

/**
 * 接口文档管理控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/api-doc")
@Tag(name = "接口文档管理", description = "API接口文档的CRUD、Swagger/OpenAPI导入")
public class ApiDocumentController {

    @Autowired
    private ApiDocumentMapper apiDocumentMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 分页查询接口文档
     */
    @GetMapping("/page")
    @Operation(summary = "分页查询接口文档")
    public Result<Map<String, Object>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页大小") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "模块名筛选") @RequestParam(required = false) String moduleName,
            @Parameter(description = "请求方式筛选") @RequestParam(required = false) String requestMethod,
            @Parameter(description = "关键字搜索") @RequestParam(required = false) String keyword) {

        LambdaQueryWrapper<ApiDocument> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(moduleName != null && !moduleName.isBlank(), ApiDocument::getModuleName, moduleName)
                .eq(requestMethod != null && !requestMethod.isBlank(), ApiDocument::getRequestMethod, requestMethod)
                .and(keyword != null && !keyword.isBlank(), w -> w
                        .like(ApiDocument::getApiName, keyword)
                        .or().like(ApiDocument::getApiPath, keyword))
                .orderByDesc(ApiDocument::getCreateTime);

        Page<ApiDocument> page = apiDocumentMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", page.getTotal());
        result.put("pages", page.getPages());
        result.put("current", page.getCurrent());
        result.put("records", page.getRecords());
        return Result.success(result);
    }

    /**
     * 根据ID查询接口文档详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "查询接口文档详情")
    public Result<ApiDocument> getById(@Parameter(description = "文档ID") @PathVariable Long id) {
        ApiDocument doc = apiDocumentMapper.selectById(id);
        if (doc == null) {
            return Result.fail(500, "接口文档不存在");
        }
        return Result.success(doc);
    }

    /**
     * 新增接口文档
     */
    @PostMapping
    @Operation(summary = "手动新增接口文档")
    public Result<ApiDocument> create(@Valid @RequestBody ApiDocument doc) {
        apiDocumentMapper.insert(doc);
        return Result.success(doc);
    }

    /**
     * 更新接口文档
     */
    @PutMapping
    @Operation(summary = "更新接口文档")
    public Result<ApiDocument> update(@RequestBody ApiDocument doc) {
        apiDocumentMapper.updateById(doc);
        return Result.success(apiDocumentMapper.selectById(doc.getId()));
    }

    /**
     * 删除接口文档
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除接口文档（逻辑删除）")
    public Result<Void> delete(@Parameter(description = "文档ID") @PathVariable Long id) {
        apiDocumentMapper.deleteById(id);
        return Result.success();
    }

    /**
     * 导入Swagger/OpenAPI JSON文件，解析并保存接口文档
     */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "导入Swagger/OpenAPI文件", description = "上传Swagger 2.0 或 OpenAPI 3.x 的JSON文件，自动解析接口信息并入库")
    public Result<Map<String, Object>> importOpenApiFile(
            @Parameter(description = "Swagger/OpenAPI JSON文件") @RequestParam("file") MultipartFile file) {

        if (file.isEmpty()) {
            return Result.fail(500, "上传文件为空");
        }

        try {
            byte[] content = file.getBytes();
            Map<String, Object> openApiDoc = objectMapper.readValue(content,
                    new TypeReference<Map<String, Object>>() {});

            List<ApiDocument> docs = parseOpenApiDoc(openApiDoc);

            if (docs.isEmpty()) {
                return Result.fail(500, "未能从文件中解析到有效接口，请确认文件为有效的OpenAPI/Swagger JSON");
            }

            int savedCount = 0;
            for (ApiDocument doc : docs) {
                apiDocumentMapper.insert(doc);
                savedCount++;
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("totalParsed", docs.size());
            result.put("savedCount", savedCount);
            result.put("documents", docs);
            log.info("OpenAPI导入成功: 解析{}个接口, 入库{}条", docs.size(), savedCount);
            return Result.success("成功导入" + savedCount + "个接口文档", result);

        } catch (Exception e) {
            log.error("导入OpenAPI文件失败", e);
            return Result.fail(500, "文件解析失败: " + e.getMessage());
        }
    }

    /**
     * 获取所有模块列表（用于筛选）
     */
    @GetMapping("/modules")
    @Operation(summary = "获取所有模块列表")
    public Result<List<String>> listModules() {
        List<ApiDocument> docs = apiDocumentMapper.selectList(
                new LambdaQueryWrapper<ApiDocument>().select(ApiDocument::getModuleName).groupBy(ApiDocument::getModuleName));
        List<String> modules = docs.stream()
                .map(ApiDocument::getModuleName)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        return Result.success(modules);
    }

    // ===================== 私有辅助方法 =====================

    @SuppressWarnings("unchecked")
    private List<ApiDocument> parseOpenApiDoc(Map<String, Object> openApiDoc) {
        List<ApiDocument> docs = new ArrayList<>();
        try {
            // 获取基础路径
            String basePath = "";
            if (openApiDoc.containsKey("host") && openApiDoc.containsKey("basePath")) {
                // Swagger 2.0格式
                basePath = (String) openApiDoc.getOrDefault("basePath", "");
            } else if (openApiDoc.containsKey("servers")) {
                // OpenAPI 3.x格式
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

                for (String method : methods.keySet()) {
                    if ("parameters".equals(method) || "summary".equals(method) || "description".equals(method)) {
                        continue;
                    }
                    String upperMethod = method.toUpperCase();
                    if (!Arrays.asList("GET", "POST", "PUT", "DELETE", "PATCH").contains(upperMethod)) {
                        continue;
                    }

                    Map<String, Object> methodDetail = (Map<String, Object>) methods.get(method);
                    if (methodDetail == null) continue;

                    ApiDocument doc = new ApiDocument();
                    doc.setApiName((String) methodDetail.getOrDefault("summary",
                            methodDetail.getOrDefault("operationId", upperMethod + " " + path)));
                    doc.setApiPath(basePath + path);
                    doc.setRequestMethod(upperMethod);
                    doc.setDescription((String) methodDetail.getOrDefault("description", ""));

                    // 提取tags作为模块名
                    List<String> tags = (List<String>) methodDetail.get("tags");
                    if (tags != null && !tags.isEmpty()) {
                        doc.setModuleName(tags.get(0));
                    }

                    // 提取请求参数
                    List<Map<String, Object>> parameters = (List<Map<String, Object>>) methodDetail.get("parameters");
                    if (parameters != null) {
                        try {
                            doc.setRequestParams(objectMapper.writeValueAsString(parameters));
                        } catch (Exception ignored) {}
                    }

                    // 提取requestBody (OpenAPI 3.x)
                    Map<String, Object> requestBody = (Map<String, Object>) methodDetail.get("requestBody");
                    if (requestBody != null) {
                        try {
                            doc.setRequestBody(objectMapper.writeValueAsString(requestBody));
                        } catch (Exception ignored) {}
                    }

                    // 提取responses
                    Map<String, Object> responses = (Map<String, Object>) methodDetail.get("responses");
                    if (responses != null) {
                        Map<String, Object> okResp = (Map<String, Object>) responses.get("200");
                        if (okResp == null) okResp = (Map<String, Object>) responses.get("201");
                        if (okResp != null) {
                            try {
                                doc.setResponseBody(objectMapper.writeValueAsString(okResp));
                            } catch (Exception ignored) {}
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
}
