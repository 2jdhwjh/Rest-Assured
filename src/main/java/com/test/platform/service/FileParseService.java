package com.test.platform.service;

import com.test.platform.entity.ApiDocument;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 文件解析服务 - 支持多种文件格式转ApiDocument
 * 策略：已知结构化格式使用程序化解析，其他格式借助AI提取
 */
public interface FileParseService {

    /**
     * 解析上传的文件，提取API接口定义
     *
     * @param file     上传的文件
     * @param modelCode AI模型标识（AI提取模式时使用）
     * @return API接口文档列表
     */
    List<ApiDocument> parse(MultipartFile file, String modelCode);
}
