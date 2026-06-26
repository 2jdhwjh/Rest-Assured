package com.test.platform.common;

/**
 * 全局常量定义
 */
public final class Constants {

    private Constants() {}

    /** 用例类型 */
    public static final String CASE_TYPE_POSITIVE = "positive";
    public static final String CASE_TYPE_NEGATIVE = "negative";
    public static final String CASE_TYPE_BOUNDARY = "boundary";
    public static final String CASE_TYPE_EXCEPTION = "exception";
    public static final String CASE_TYPE_AUTH = "auth";
    public static final String CASE_TYPE_DEPENDENCY = "dependency";

    /** 用例优先级 */
    public static final String PRIORITY_P0 = "P0";
    public static final String PRIORITY_P1 = "P1";
    public static final String PRIORITY_P2 = "P2";
    public static final String PRIORITY_P3 = "P3";

    /** 执行状态 */
    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_FINISHED = "FINISHED";
    public static final String STATUS_ABORTED = "ABORTED";
    public static final String STATUS_PASS = "PASS";
    public static final String STATUS_FAIL = "FAIL";
    public static final String STATUS_SKIP = "SKIP";

    /** 断言类型 */
    public static final String ASSERT_TYPE_STATUS = "status";
    public static final String ASSERT_TYPE_JSON_PATH = "jsonPath";
    public static final String ASSERT_TYPE_SCHEMA = "schema";
    public static final String ASSERT_TYPE_DB = "db";
    public static final String ASSERT_TYPE_TIME = "time";

    /** 环境标识 */
    public static final String ENV_DEV = "dev";
    public static final String ENV_TEST = "test";
    public static final String ENV_STAGING = "staging";

    /** AI模型 */
    public static final String MODEL_DOUBAO = "doubao";

    /** 占位符前缀与后缀 */
    public static final String PLACEHOLDER_PREFIX = "${";
    public static final String PLACEHOLDER_SUFFIX = "}";

    /** 前缀 */
    public static final String TOKEN_PREFIX = "Bearer ";

    /** AI重试 */
    public static final int AI_MAX_RETRY = 3;
}