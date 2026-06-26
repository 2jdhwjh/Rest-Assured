package com.test.platform.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 统一返回码枚举
 * 业务状态码约定：2xx-成功, 4xx-客户端错误, 5xx-服务端错误
 */
@Getter
@AllArgsConstructor
public enum ResultCode {

    /** 成功 */
    SUCCESS(200, "操作成功"),

    /** 参数错误 */
    PARAM_ERROR(400, "参数校验失败"),
    PARAM_MISSING(401, "缺少必填参数"),

    /** 业务错误 */
    BUSINESS_ERROR(500, "业务处理异常"),
    DATA_NOT_FOUND(501, "数据不存在"),
    DATA_DUPLICATE(502, "数据重复"),
    CASE_EXECUTE_FAIL(503, "用例执行失败"),
    AI_GENERATE_FAIL(504, "AI生成用例失败"),
    AI_FORMAT_ERROR(505, "AI返回格式校验失败"),

    /** 系统错误 */
    SYSTEM_ERROR(999, "系统异常，请联系管理员"),
    DB_ERROR(1000, "数据库操作异常"),
    IO_ERROR(1001, "文件读写异常"),
    NETWORK_ERROR(1002, "网络请求异常"),
    MOCK_ERROR(1003, "Mock服务异常");

    private final int code;
    private final String message;
}