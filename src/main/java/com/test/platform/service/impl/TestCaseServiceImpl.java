package com.test.platform.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.write.style.column.LongestMatchColumnWidthStyleStrategy;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.test.platform.common.CommonUtil;
import com.test.platform.dto.TestCaseQueryDTO;
import com.test.platform.entity.TestCase;
import com.test.platform.entity.TestSuite;
import com.test.platform.mapper.TestCaseMapper;
import com.test.platform.mapper.TestSuiteMapper;
import com.test.platform.service.TestCaseService;
import com.test.platform.vo.TestCaseVO;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 测试用例管理服务实现
 */
@Slf4j
@Service
public class TestCaseServiceImpl implements TestCaseService {

    @Autowired
    private TestCaseMapper testCaseMapper;

    @Autowired
    private TestSuiteMapper testSuiteMapper;

    @Override
    public Page<TestCaseVO> pageQuery(TestCaseQueryDTO query) {
        LambdaQueryWrapper<TestCase> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(query.getCaseName() != null, TestCase::getCaseName, query.getCaseName())
                .eq(query.getCaseType() != null, TestCase::getCaseType, query.getCaseType())
                .eq(query.getPriority() != null, TestCase::getPriority, query.getPriority())
                .eq(query.getModuleName() != null, TestCase::getModuleName, query.getModuleName())
                .eq(query.getSuiteId() != null, TestCase::getSuiteId, query.getSuiteId())
                .eq(query.getEnableFlag() != null, TestCase::getEnableFlag, query.getEnableFlag())
                .orderByDesc(TestCase::getCreateTime);

        Page<TestCase> page = testCaseMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);

        // 转换为VO
        Page<TestCaseVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<TestCaseVO> voList = page.getRecords().stream().map(tc -> {
            TestCaseVO vo = new TestCaseVO();
            BeanUtil.copyProperties(tc, vo);
            // 填充套件名称
            if (tc.getSuiteId() != null) {
                TestSuite suite = testSuiteMapper.selectById(tc.getSuiteId());
                if (suite != null) {
                    vo.setSuiteName(suite.getSuiteName());
                }
            }
            return vo;
        }).collect(Collectors.toList());
        voPage.setRecords(voList);
        return voPage;
    }

    @Override
    public TestCaseVO getById(Long id) {
        TestCase tc = testCaseMapper.selectById(id);
        if (tc == null) {
            return null;
        }
        TestCaseVO vo = new TestCaseVO();
        BeanUtil.copyProperties(tc, vo);
        if (tc.getSuiteId() != null) {
            TestSuite suite = testSuiteMapper.selectById(tc.getSuiteId());
            if (suite != null) {
                vo.setSuiteName(suite.getSuiteName());
            }
        }
        return vo;
    }

    @Override
    @Transactional
    public TestCase create(TestCase testCase) {
        testCaseMapper.insert(testCase);
        return testCase;
    }

    @Override
    @Transactional
    public TestCase update(TestCase testCase) {
        testCaseMapper.updateById(testCase);
        return testCaseMapper.selectById(testCase.getId());
    }

    @Override
    @Transactional
    public void delete(Long id) {
        testCaseMapper.deleteById(id);
    }

    @Override
    @Transactional
    public int importExcel(InputStream inputStream, boolean overwrite) {
        List<TestCase> cases = new ArrayList<>();
        EasyExcel.read(inputStream, TestCase.class, new TestCaseExcelListener(testCaseMapper, overwrite, cases))
                .sheet().doRead();
        return cases.size();
    }

    @Override
    public void exportExcel(TestCaseQueryDTO query, HttpServletResponse response) {
        try {
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setCharacterEncoding("utf-8");
            String fileName = URLEncoder.encode("测试用例导出_" + LocalDateTimeUtil.formatNormal(LocalDateTimeUtil.now()), StandardCharsets.UTF_8);
            response.setHeader("Content-disposition", "attachment;filename*=UTF-8''" + fileName + ".xlsx");

            LambdaQueryWrapper<TestCase> wrapper = new LambdaQueryWrapper<>();
            wrapper.like(query.getCaseName() != null, TestCase::getCaseName, query.getCaseName())
                    .eq(query.getCaseType() != null, TestCase::getCaseType, query.getCaseType())
                    .orderByDesc(TestCase::getCreateTime);

            List<TestCase> list = testCaseMapper.selectList(wrapper);
            EasyExcel.write(response.getOutputStream(), TestCase.class)
                    .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                    .sheet("测试用例")
                    .doWrite(list);
        } catch (IOException e) {
            log.error("导出Excel失败", e);
            throw new RuntimeException("导出Excel失败: " + e.getMessage());
        }
    }

    @Override
    public void downloadTemplate(HttpServletResponse response) {
        exportExcel(new TestCaseQueryDTO(), response);
    }

    @Override
    public List<TestCase> listBySuiteId(Long suiteId) {
        return testCaseMapper.selectBySuiteId(suiteId);
    }
}

/**
 * EasyExcel读取监听器
 */
@Slf4j
class TestCaseExcelListener extends com.alibaba.excel.event.AnalysisEventListener<TestCase> {

    private final TestCaseMapper testCaseMapper;
    private final boolean overwrite;
    private final List<TestCase> cases;

    public TestCaseExcelListener(TestCaseMapper testCaseMapper, boolean overwrite, List<TestCase> cases) {
        this.testCaseMapper = testCaseMapper;
        this.overwrite = overwrite;
        this.cases = cases;
    }

    @Override
    public void invoke(TestCase tc, com.alibaba.excel.context.AnalysisContext context) {
        if (tc.getCaseName() == null) {
            return;
        }
        // 检查重复
        int existCount = testCaseMapper.countByCaseName(tc.getCaseName());
        if (existCount > 0 && !overwrite) {
            log.info("用例[{}]已存在，跳过", tc.getCaseName());
            return;
        }
        testCaseMapper.insert(tc);
        cases.add(tc);
    }

    @Override
    public void doAfterAllAnalysed(com.alibaba.excel.context.AnalysisContext context) {
        log.info("Excel导入完成，共处理{}条用例", cases.size());
    }
}