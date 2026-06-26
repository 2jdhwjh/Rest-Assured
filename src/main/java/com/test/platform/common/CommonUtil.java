package com.test.platform.common;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 通用工具类
 */
@Slf4j
public final class CommonUtil {

    private CommonUtil() {}

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * 对象转JSON字符串
     */
    public static String toJson(Object obj) {
        try {
            return OBJECT_MAPPER.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.error("对象转JSON失败", e);
            return "{}";
        }
    }

    /**
     * JSON字符串转对象
     */
    public static <T> T fromJson(String json, Class<T> clazz) {
        try {
            return OBJECT_MAPPER.readValue(json, clazz);
        } catch (JsonProcessingException e) {
            log.error("JSON转对象失败: json={}", json, e);
            return null;
        }
    }

    /**
     * 格式化JSON（美化输出）
     */
    public static String prettyJson(String json) {
        try {
            Object obj = OBJECT_MAPPER.readValue(json, Object.class);
            return OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(obj);
        } catch (Exception e) {
            return json;
        }
    }

    /**
     * 替换字符串中的占位符 ${varName}
     *
     * @param template 模板字符串
     * @param varName  变量名
     * @param value    替换值
     * @return 替换后的字符串
     */
    public static String replacePlaceholder(String template, String varName, String value) {
        if (StrUtil.isBlank(template) || StrUtil.isBlank(varName)) {
            return template;
        }
        return template.replace(Constants.PLACEHOLDER_PREFIX + varName + Constants.PLACEHOLDER_SUFFIX,
                value != null ? value : "");
    }

    /**
     * 提取文本中所有占位符变量名
     */
    public static java.util.Set<String> extractPlaceholders(String text) {
        java.util.Set<String> result = new java.util.HashSet<>();
        if (StrUtil.isBlank(text)) {
            return result;
        }
        Pattern pattern = Pattern.compile("\\$\\{([^}]+)}");
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            result.add(matcher.group(1));
        }
        return result;
    }

    /**
     * API Key 脱敏展示
     * 保留前4位和后4位，中间用*代替
     */
    public static String maskApiKey(String apiKey) {
        if (StrUtil.isBlank(apiKey) || apiKey.length() <= 8) {
            return "****";
        }
        return apiKey.substring(0, 4) + "****" + apiKey.substring(apiKey.length() - 4);
    }

    /**
     * SHA256加密
     */
    public static String sha256(String input) {
        return DigestUtil.sha256Hex(input);
    }

    /**
     * 生成UUID（无横线）
     */
    public static String uuid() {
        return cn.hutool.core.util.IdUtil.fastSimpleUUID();
    }
}