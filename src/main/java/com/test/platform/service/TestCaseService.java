package com.test.platform.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.test.platform.dto.TestCaseQueryDTO;
import com.test.platform.entity.TestCase;
import com.test.platform.vo.TestCaseVO;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;

/**
 * 测试用例管理服务接口
 */
public interface TestCaseService {

    /** 分页查询 */
    Page<TestCaseVO> pageQuery(TestCaseQueryDTO query);

    /** 根据ID查询 */
    TestCaseVO getById(Long id);

    /** 新增用例 */
    TestCase create(TestCase testCase);

    /** 更新用例 */
    TestCase update(TestCase testCase);

    /** 删除用例 */
    void delete(Long id);

    /** 批量导入Excel */
    int importExcel(java.io.InputStream inputStream, boolean overwrite);

    /** 导出Excel */
    void exportExcel(TestCaseQueryDTO query, HttpServletResponse response);

    /** 下载导入模板 */
    void downloadTemplate(HttpServletResponse response);

    /** 根据套件ID获取用例列表 */
    List<TestCase> listBySuiteId(Long suiteId);
}