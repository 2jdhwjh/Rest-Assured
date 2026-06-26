package com.test.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.test.platform.entity.ApiDocument;
import org.apache.ibatis.annotations.Mapper;

/**
 * 接口文档表 Mapper
 */
@Mapper
public interface ApiDocumentMapper extends BaseMapper<ApiDocument> {
}