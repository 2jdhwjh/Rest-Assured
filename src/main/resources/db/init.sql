-- ============================================================
-- AI测试平台 - 数据库初始化脚本
-- 库名: ai_test_platform, 字符集: utf8mb4
-- ============================================================

CREATE DATABASE IF NOT EXISTS ai_test_platform
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE ai_test_platform;

-- ============================================================
-- 1. api_document 接口文档表
-- ============================================================
DROP TABLE IF EXISTS api_document;
CREATE TABLE api_document (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    api_name VARCHAR(200) NOT NULL COMMENT '接口名称',
    api_path VARCHAR(500) NOT NULL COMMENT '接口路径',
    request_method VARCHAR(10) NOT NULL COMMENT '请求方式(GET/POST/PUT/DELETE)',
    request_headers TEXT COMMENT '请求头(JSON格式)',
    request_params TEXT COMMENT '请求参数(JSON格式)',
    request_body TEXT COMMENT '请求体示例(JSON格式)',
    response_body TEXT COMMENT '响应体示例(JSON格式)',
    module_name VARCHAR(100) COMMENT '所属模块',
    description VARCHAR(500) COMMENT '接口描述',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted TINYINT DEFAULT 0 COMMENT '逻辑删除(0-未删除 1-已删除)',
    INDEX idx_module (module_name),
    INDEX idx_method (request_method)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='接口文档表';

-- ============================================================
-- 2. test_case 测试用例表
-- ============================================================
DROP TABLE IF EXISTS test_case;
CREATE TABLE test_case (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    case_name VARCHAR(200) NOT NULL COMMENT '用例名称',
    case_type VARCHAR(20) NOT NULL COMMENT '用例类型(positive/negative/boundary/exception/auth/dependency)',
    priority VARCHAR(10) NOT NULL COMMENT '优先级(P0/P1/P2/P3)',
    module_name VARCHAR(100) COMMENT '所属模块',
    tags VARCHAR(500) COMMENT '标签(逗号分隔)',
    -- 接口信息
    request_method VARCHAR(10) NOT NULL COMMENT '请求方式',
    request_url VARCHAR(500) NOT NULL COMMENT '请求路径(支持${变量名}占位符)',
    request_headers TEXT COMMENT '请求头(JSON,支持占位符)',
    request_body TEXT COMMENT '请求体(JSON,支持占位符)',
    request_params TEXT COMMENT '请求参数(JSON,支持占位符)',
    -- 断言规则(JSON数组)
    assert_rules TEXT COMMENT '断言规则JSON数组:[{"type":"status","expected":200},{"type":"jsonPath","path":"$.code","expected":"0"},...]',
    assert_json_schema TEXT COMMENT 'JSON Schema校验模板',
    assert_db_sql TEXT COMMENT '数据库断言SQL',
    assert_db_expected TEXT COMMENT '数据库断言期望值',
    -- 依赖配置
    depend_case_id BIGINT COMMENT '依赖用例ID',
    depend_extract_path VARCHAR(200) COMMENT '从依赖用例响应提取字段的JSONPath',
    depend_inject_target VARCHAR(50) COMMENT '注入目标(headers/params/body)',
    -- 执行配置
    retry_count INT DEFAULT 0 COMMENT '失败重试次数',
    timeout_ms BIGINT DEFAULT 30000 COMMENT '超时时间(毫秒)',
    enable_flag TINYINT DEFAULT 1 COMMENT '启用标识(1-启用 0-禁用)',
    suite_id BIGINT COMMENT '所属套件ID',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    INDEX idx_case_type (case_type),
    INDEX idx_priority (priority),
    INDEX idx_module (module_name),
    INDEX idx_suite (suite_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测试用例表';

-- ============================================================
-- 3. test_suite 测试套件表
-- ============================================================
DROP TABLE IF EXISTS test_suite;
CREATE TABLE test_suite (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    suite_name VARCHAR(200) NOT NULL COMMENT '套件名称',
    description VARCHAR(500) COMMENT '套件描述',
    env_code VARCHAR(20) DEFAULT 'dev' COMMENT '执行环境(dev/test/staging)',
    cron_expression VARCHAR(50) COMMENT '定时执行Cron表达式',
    enable_flag TINYINT DEFAULT 1 COMMENT '启用标识',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted TINYINT DEFAULT 0 COMMENT '逻辑删除'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测试套件表';

-- ============================================================
-- 4. test_execute_record 测试执行记录表（批次统计）
-- ============================================================
DROP TABLE IF EXISTS test_execute_record;
CREATE TABLE test_execute_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    batch_no VARCHAR(64) NOT NULL COMMENT '批次号(UUID)',
    suite_id BIGINT COMMENT '套件ID',
    env_code VARCHAR(20) NOT NULL COMMENT '执行环境',
    total_count INT DEFAULT 0 COMMENT '总用例数',
    pass_count INT DEFAULT 0 COMMENT '通过数',
    fail_count INT DEFAULT 0 COMMENT '失败数',
    skip_count INT DEFAULT 0 COMMENT '跳过数',
    pass_rate DECIMAL(5,2) COMMENT '通过率',
    total_duration_ms BIGINT DEFAULT 0 COMMENT '总耗时(毫秒)',
    status VARCHAR(20) DEFAULT 'RUNNING' COMMENT '执行状态(RUNNING/FINISHED/ABORTED)',
    start_time DATETIME COMMENT '开始时间',
    end_time DATETIME COMMENT '结束时间',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    is_deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    UNIQUE KEY uk_batch_no (batch_no),
    INDEX idx_suite (suite_id),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测试执行记录表';

-- ============================================================
-- 5. test_case_result 用例执行详情表
-- ============================================================
DROP TABLE IF EXISTS test_case_result;
CREATE TABLE test_case_result (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    batch_no VARCHAR(64) NOT NULL COMMENT '批次号',
    execute_record_id BIGINT COMMENT '执行记录ID',
    case_id BIGINT NOT NULL COMMENT '用例ID',
    case_name VARCHAR(200) COMMENT '用例名称',
    status VARCHAR(20) NOT NULL COMMENT '执行状态(PASS/FAIL/SKIP)',
    request_url VARCHAR(2000) COMMENT '实际请求URL',
    request_method VARCHAR(10) COMMENT '请求方式',
    request_headers TEXT COMMENT '实际请求头',
    request_body TEXT COMMENT '实际请求体',
    response_status_code INT COMMENT '响应状态码',
    response_headers TEXT COMMENT '响应头',
    response_body MEDIUMTEXT COMMENT '响应体',
    exception_stack TEXT COMMENT '异常堆栈',
    assert_results TEXT COMMENT '断言结果详情',
    duration_ms BIGINT DEFAULT 0 COMMENT '执行耗时(毫秒)',
    retry_index INT DEFAULT 0 COMMENT '当前重试次数',
    execute_time DATETIME COMMENT '执行时间',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    is_deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    INDEX idx_batch_no (batch_no),
    INDEX idx_case (case_id),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用例执行详情表';

-- ============================================================
-- 6. ai_model_config AI模型配置表
-- ============================================================
DROP TABLE IF EXISTS ai_model_config;
CREATE TABLE ai_model_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    model_code VARCHAR(50) NOT NULL COMMENT '模型标识(doubao/deepseek)',
    model_name VARCHAR(100) NOT NULL COMMENT '模型名称',
    api_url VARCHAR(500) NOT NULL COMMENT 'API地址',
    api_key VARCHAR(500) NOT NULL COMMENT 'API密钥(加密存储)',
    model_params TEXT COMMENT '模型参数(JSON:temperature/max_tokens等)',
    enable_flag TINYINT DEFAULT 1 COMMENT '启用标识',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    UNIQUE KEY uk_model_code (model_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI模型配置表';

-- ============================================================
-- 7. sys_env 环境配置表
-- ============================================================
DROP TABLE IF EXISTS sys_env;
CREATE TABLE sys_env (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    env_code VARCHAR(20) NOT NULL COMMENT '环境标识(dev/test/staging)',
    env_name VARCHAR(100) NOT NULL COMMENT '环境名称',
    base_url VARCHAR(500) NOT NULL COMMENT '接口Base URL',
    db_host VARCHAR(100) COMMENT '数据库地址',
    db_port INT COMMENT '数据库端口',
    db_name VARCHAR(100) COMMENT '数据库名称',
    db_username VARCHAR(100) COMMENT '数据库用户名',
    db_password VARCHAR(200) COMMENT '数据库密码(加密)',
    description VARCHAR(500) COMMENT '环境描述',
    status TINYINT DEFAULT 1 COMMENT '状态(1-启用 0-禁用)',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    UNIQUE KEY uk_env_code (env_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='环境配置表';

-- ============================================================
-- 8. sys_global_var 全局变量表
-- ============================================================
DROP TABLE IF EXISTS sys_global_var;
CREATE TABLE sys_global_var (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    var_name VARCHAR(100) NOT NULL COMMENT '变量名',
    var_value VARCHAR(2000) NOT NULL COMMENT '变量值',
    env_code VARCHAR(20) NOT NULL COMMENT '所属环境标识',
    var_type VARCHAR(20) DEFAULT 'STRING' COMMENT '变量类型(STRING/NUMBER/JSON)',
    description VARCHAR(500) COMMENT '变量描述',
    enable_flag TINYINT DEFAULT 1 COMMENT '启用标识',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    is_deleted TINYINT DEFAULT 0 COMMENT '逻辑删除',
    UNIQUE KEY uk_var_env (var_name, env_code),
    INDEX idx_env (env_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='全局变量表';

-- ============================================================
-- 初始化数据
-- ============================================================

-- 环境配置
INSERT INTO sys_env(env_code, env_name, base_url, description) VALUES
('dev', '开发环境', 'http://localhost:8080', '本地开发环境'),
('test', '测试环境', 'http://test-server:8080', '测试环境'),
('staging', '预发布环境', 'http://staging-server:8080', '预发布环境');

-- 全局变量
INSERT INTO sys_global_var(var_name, var_value, env_code, description) VALUES
('token', 'Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...', 'dev', '开发环境认证Token'),
('appKey', 'dev-app-key-123456', 'dev', '应用密钥'),
('token', 'Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...', 'test', '测试环境认证Token'),
('appKey', 'test-app-key-789012', 'test', '应用密钥'),
('token', 'Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...', 'staging', '预发布环境认证Token'),
('appKey', 'staging-app-key-345678', 'staging', '应用密钥');

-- AI模型配置 — 仅支持豆包（火山引擎方舟）
-- api_url: 火山引擎方舟 Chat Completions 地址（固定值）
-- api_key: 火山引擎方舟 API Key（必填）
-- model_params.model_name: 推理接入点ID（必填，在方舟控制台创建）
INSERT INTO ai_model_config(model_code, model_name, api_url, api_key, model_params) VALUES
('doubao', '豆包大模型', 'https://ark.cn-beijing.volces.com/api/v3/chat/completions',
 'ark-30ffa6cf-835c-4a0a-9fbb-ee992db26798-a3be0',
 '{"temperature":0.7,"max_tokens":4096,"model_name":"ep-20260616153022-4qglx"}');
