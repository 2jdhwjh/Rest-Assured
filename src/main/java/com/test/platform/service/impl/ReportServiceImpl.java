package com.test.platform.service.impl;

import cn.hutool.core.util.IdUtil;
import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.markuputils.MarkupHelper;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.aventstack.extentreports.reporter.configuration.Theme;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.test.platform.common.Constants;
import com.test.platform.entity.TestCaseResult;
import com.test.platform.entity.TestExecuteRecord;
import com.test.platform.mapper.TestCaseResultMapper;
import com.test.platform.mapper.TestExecuteRecordMapper;
import com.test.platform.service.ReportService;
import com.test.platform.vo.ExecuteResultVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 报告服务实现
 */
@Slf4j
@Service
public class ReportServiceImpl implements ReportService {

    @Autowired
    private TestExecuteRecordMapper testExecuteRecordMapper;

    @Autowired
    private TestCaseResultMapper testCaseResultMapper;

    @Value("${test.platform.allure-results-dir:target/allure-results}")
    private String allureResultsDir;

    @Value("${test.platform.extent-report-dir:target/extent-reports}")
    private String extentReportDir;

    @Override
    public List<TestExecuteRecord> listRecords() {
        return testExecuteRecordMapper.selectList(null);
    }

    @Override
    public TestExecuteRecord getByBatchNo(String batchNo) {
        return testExecuteRecordMapper.selectByBatchNo(batchNo);
    }

    @Override
    public ExecuteResultVO getFullResultByBatchNo(String batchNo) {
        TestExecuteRecord record = testExecuteRecordMapper.selectByBatchNo(batchNo);
        if (record == null) return null;

        ExecuteResultVO vo = new ExecuteResultVO();
        vo.setBatchNo(record.getBatchNo());
        vo.setEnvCode(record.getEnvCode());
        vo.setTotalCount(record.getTotalCount());
        vo.setPassCount(record.getPassCount());
        vo.setFailCount(record.getFailCount());
        vo.setSkipCount(record.getSkipCount());
        vo.setPassRate(record.getPassRate());
        vo.setTotalDurationMs(record.getTotalDurationMs());
        vo.setStatus(record.getStatus());
        vo.setStartTime(record.getStartTime());
        vo.setEndTime(record.getEndTime());

        // 获取用例级别详情
        List<TestCaseResult> caseResults = testCaseResultMapper.selectByBatchNo(batchNo);
        List<ExecuteResultVO.CaseResultDetail> details = caseResults.stream().map(cr -> {
            ExecuteResultVO.CaseResultDetail detail = new ExecuteResultVO.CaseResultDetail();
            detail.setCaseId(cr.getCaseId());
            detail.setCaseName(cr.getCaseName());
            detail.setStatus(cr.getStatus());
            detail.setDurationMs(cr.getDurationMs());
            detail.setRequestUrl(cr.getRequestUrl());
            detail.setResponseStatusCode(cr.getResponseStatusCode());
            detail.setExceptionStack(cr.getExceptionStack());
            return detail;
        }).collect(Collectors.toList());
        vo.setDetails(details);

        return vo;
    }

    @Override
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new LinkedHashMap<>();

        List<TestExecuteRecord> records = testExecuteRecordMapper.selectList(null);
        stats.put("totalExecutions", records.size());

        long totalCases = records.stream().mapToInt(r -> r.getTotalCount() != null ? r.getTotalCount() : 0).sum();
        long totalPassed = records.stream().mapToInt(r -> r.getPassCount() != null ? r.getPassCount() : 0).sum();
        long totalFailed = records.stream().mapToInt(r -> r.getFailCount() != null ? r.getFailCount() : 0).sum();
        long totalSkipped = records.stream().mapToInt(r -> r.getSkipCount() != null ? r.getSkipCount() : 0).sum();

        stats.put("totalCases", totalCases);
        stats.put("totalPassed", totalPassed);
        stats.put("totalFailed", totalFailed);
        stats.put("totalSkipped", totalSkipped);
        stats.put("overallPassRate", totalCases > 0 ?
                String.format("%.2f%%", totalPassed * 100.0 / totalCases) : "N/A");

        // 最近10次执行趋势
        List<Map<String, Object>> recentTrend = records.stream()
                .sorted(Comparator.comparing(TestExecuteRecord::getCreateTime, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(10)
                .map(r -> {
                    Map<String, Object> point = new LinkedHashMap<>();
                    point.put("batchNo", r.getBatchNo());
                    point.put("envCode", r.getEnvCode());
                    point.put("passRate", r.getPassRate());
                    point.put("totalCount", r.getTotalCount());
                    point.put("passCount", r.getPassCount());
                    point.put("failCount", r.getFailCount());
                    point.put("durationMs", r.getTotalDurationMs());
                    point.put("createTime", r.getCreateTime());
                    return point;
                }).collect(Collectors.toList());
        stats.put("recentTrend", recentTrend);

        return stats;
    }

    @Override
    public String getAllureReportPath(String batchNo) {
        return allureResultsDir + "/" + batchNo;
    }

    @Override
    public String getExtentReportPath(String batchNo) {
        return extentReportDir + "/report-" + batchNo + ".html";
    }

    @Override
    public int generateAllureResults(String batchNo) {
        TestExecuteRecord record = testExecuteRecordMapper.selectByBatchNo(batchNo);
        if (record == null) {
            log.warn("批次号[{}]不存在，无法生成Allure结果", batchNo);
            return 0;
        }

        List<TestCaseResult> caseResults = testCaseResultMapper.selectByBatchNo(batchNo);
        if (caseResults.isEmpty()) {
            log.warn("批次号[{}]没有用例结果，无法生成Allure结果", batchNo);
            return 0;
        }

        String batchDir = allureResultsDir + "/" + batchNo;
        File dir = new File(batchDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        // 清理旧的附件文件
        File[] oldFiles = dir.listFiles((d, name) -> name.endsWith("-attachment.txt") || name.endsWith("-attachment.json"));
        if (oldFiles != null) {
            for (File f : oldFiles) f.delete();
        }

        ObjectMapper mapper = new ObjectMapper();
        String containerUuid = IdUtil.fastSimpleUUID();
        List<String> childUuids = new ArrayList<>();
        String hostname = getHostname();

        long suiteStart = toEpochMilli(record.getStartTime());
        long suiteStop = toEpochMilli(record.getEndTime());

        for (int i = 0; i < caseResults.size(); i++) {
            TestCaseResult cr = caseResults.get(i);
            try {
                String resultUuid = IdUtil.fastSimpleUUID();
                childUuids.add(resultUuid);

                // 每条用例独立的时间戳
                long caseStart = toEpochMilli(cr.getExecuteTime());
                long caseStop = caseStart + (cr.getDurationMs() != null ? cr.getDurationMs() : 0);

                Map<String, Object> resultJson = new LinkedHashMap<>();
                resultJson.put("uuid", resultUuid);
                resultJson.put("historyId", resultUuid);
                resultJson.put("fullName", cr.getCaseName());
                resultJson.put("name", cr.getCaseName());
                resultJson.put("status", mapAllureStatus(cr.getStatus()));
                resultJson.put("stage", "finished");
                resultJson.put("description", buildAllureDescription(cr));
                resultJson.put("start", caseStart);
                resultJson.put("stop", caseStop);

                // labels 标签（Allure分类必需）
                resultJson.put("labels", buildAllureLabels(batchNo, cr.getCaseName(), hostname));
                resultJson.put("links", Collections.emptyList());
                resultJson.put("parameters", Collections.emptyList());

                // 失败时附加错误信息
                if (Constants.STATUS_FAIL.equals(cr.getStatus())) {
                    Map<String, Object> statusDetails = new LinkedHashMap<>();
                    statusDetails.put("message", cr.getAssertResults() != null ?
                            truncateStr(cr.getAssertResults(), 500) : "用例执行失败");
                    statusDetails.put("trace", cr.getExceptionStack() != null ?
                            truncateStr(cr.getExceptionStack(), 2000) : "");
                    resultJson.put("statusDetails", statusDetails);
                } else {
                    resultJson.put("statusDetails", Collections.emptyMap());
                }

                // 添加请求/响应步骤
                List<Map<String, Object>> steps = new ArrayList<>();
                if (cr.getRequestUrl() != null) {
                    steps.add(buildAllureStep("发送请求: " + cr.getRequestMethod() + " " + cr.getRequestUrl(),
                            mapStepStatus(cr.getStatus()), caseStart,
                            caseStart + (cr.getDurationMs() != null ? cr.getDurationMs() / 2 : 0)));
                }
                if (cr.getResponseStatusCode() != null) {
                    steps.add(buildAllureStep("收到响应: HTTP " + cr.getResponseStatusCode()
                                    + " (耗时" + cr.getDurationMs() + "ms)",
                            mapStepStatus(cr.getStatus()), caseStart, caseStop));
                }
                resultJson.put("steps", steps);

                // 挂载请求响应附件（写入独立文件）
                List<Map<String, Object>> attachments = new ArrayList<>();
                if (cr.getRequestBody() != null && !cr.getRequestBody().isEmpty()) {
                    String attachFile = writeAttachmentFile(batchDir, resultUuid, "request-body",
                            cr.getRequestBody(), "application/json");
                    attachments.add(buildAllureAttachmentFile("请求体", "application/json", attachFile));
                }
                if (cr.getResponseBody() != null && !cr.getResponseBody().isEmpty()) {
                    String attachFile = writeAttachmentFile(batchDir, resultUuid, "response-body",
                            cr.getResponseBody(), "application/json");
                    attachments.add(buildAllureAttachmentFile("响应体", "application/json", attachFile));
                }
                if (cr.getAssertResults() != null) {
                    String attachFile = writeAttachmentFile(batchDir, resultUuid, "assert-results",
                            cr.getAssertResults(), "text/plain");
                    attachments.add(buildAllureAttachmentFile("断言结果", "text/plain", attachFile));
                }
                resultJson.put("attachments", attachments);

                // 写入结果文件
                File resultFile = new File(batchDir, resultUuid + "-result.json");
                writeJsonFile(resultFile, resultJson, mapper);

            } catch (Exception e) {
                log.error("生成用例[{}]的Allure结果文件失败", cr.getCaseName(), e);
            }
        }

        // 生成容器文件
        try {
            Map<String, Object> containerJson = new LinkedHashMap<>();
            containerJson.put("uuid", containerUuid);
            containerJson.put("name", "批次执行: " + batchNo);
            containerJson.put("children", childUuids);
            containerJson.put("befores", Collections.emptyList());
            containerJson.put("afters", Collections.emptyList());
            containerJson.put("start", suiteStart);
            containerJson.put("stop", suiteStop);

            File containerFile = new File(batchDir, containerUuid + "-container.json");
            writeJsonFile(containerFile, containerJson, mapper);
        } catch (Exception e) {
            log.error("生成Allure容器文件失败", e);
        }

        log.info("Allure结果文件已生成到: {}, 共{}条用例结果", batchDir, childUuids.size());
        return childUuids.size();
    }

    @Override
    public String generateExtentReport(String batchNo) {
        TestExecuteRecord record = testExecuteRecordMapper.selectByBatchNo(batchNo);
        if (record == null) {
            log.warn("批次号[{}]不存在，无法生成ExtentReports报告", batchNo);
            return null;
        }

        List<TestCaseResult> caseResults = testCaseResultMapper.selectByBatchNo(batchNo);
        if (caseResults.isEmpty()) {
            log.warn("批次号[{}]没有用例结果，无法生成ExtentReports报告", batchNo);
            return null;
        }

        // 确保目录存在
        File dir = new File(extentReportDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }

        String reportPath = extentReportDir + "/report-" + batchNo + ".html";

        ExtentSparkReporter sparkReporter = new ExtentSparkReporter(reportPath);
        sparkReporter.config().setTheme(Theme.STANDARD);
        sparkReporter.config().setDocumentTitle("AI测试平台 - 测试报告");
        sparkReporter.config().setReportName("批次执行报告: " + batchNo);
        sparkReporter.config().setTimeStampFormat("yyyy-MM-dd HH:mm:ss");

        ExtentReports extent = new ExtentReports();
        extent.attachReporter(sparkReporter);
        extent.setSystemInfo("平台", "AI测试平台 v1.0.0");
        extent.setSystemInfo("环境", record.getEnvCode() != null ? record.getEnvCode() : "N/A");
        extent.setSystemInfo("批次号", batchNo);

        // 概览统计
        String passRate = record.getPassRate() != null ? record.getPassRate() + "%" : "N/A";
        extent.setSystemInfo("总用例数", String.valueOf(record.getTotalCount() != null ? record.getTotalCount() : 0));
        extent.setSystemInfo("通过数", String.valueOf(record.getPassCount() != null ? record.getPassCount() : 0));
        extent.setSystemInfo("失败数", String.valueOf(record.getFailCount() != null ? record.getFailCount() : 0));
        extent.setSystemInfo("通过率", passRate);
        if (record.getTotalDurationMs() != null) {
            extent.setSystemInfo("总耗时", record.getTotalDurationMs() + "ms");
        }

        // 逐个用例生成测试节点
        for (TestCaseResult cr : caseResults) {
            String testName = cr.getCaseName() != null ? cr.getCaseName() : "用例-" + cr.getCaseId();
            ExtentTest test = extent.createTest(testName);

            // 基本信息（使用 MarkupHelper 进行安全的HTML渲染）
            if (cr.getRequestMethod() != null && cr.getRequestUrl() != null) {
                test.info(MarkupHelper.createLabel(
                        cr.getRequestMethod() + " " + cr.getRequestUrl(),
                        com.aventstack.extentreports.markuputils.ExtentColor.BLUE));
            }
            if (cr.getDurationMs() != null) {
                test.info("耗时: " + cr.getDurationMs() + "ms");
            }
            if (cr.getResponseStatusCode() != null) {
                int statusCode = cr.getResponseStatusCode();
                com.aventstack.extentreports.markuputils.ExtentColor color =
                        statusCode >= 200 && statusCode < 300
                                ? com.aventstack.extentreports.markuputils.ExtentColor.GREEN
                                : com.aventstack.extentreports.markuputils.ExtentColor.RED;
                test.info(MarkupHelper.createLabel("HTTP " + statusCode, color));
            }

            // 请求体
            if (cr.getRequestBody() != null && !cr.getRequestBody().isEmpty()) {
                test.info("<b>请求体:</b>");
                test.info(MarkupHelper.createCodeBlock(truncateStr(cr.getRequestBody(), 5000)));
            }

            // 响应体
            if (cr.getResponseBody() != null && !cr.getResponseBody().isEmpty()) {
                test.info("<b>响应体:</b>");
                test.info(MarkupHelper.createCodeBlock(truncateStr(cr.getResponseBody(), 5000)));
            }

            // 断言结果
            if (cr.getAssertResults() != null) {
                test.info("<b>断言结果:</b>");
                test.info(MarkupHelper.createCodeBlock(cr.getAssertResults()));
            }

            // 状态与异常
            if (Constants.STATUS_PASS.equals(cr.getStatus())) {
                test.pass("通过");
            } else if (Constants.STATUS_FAIL.equals(cr.getStatus())) {
                if (cr.getExceptionStack() != null) {
                    test.fail(MarkupHelper.createCodeBlock(
                            truncateStr(cr.getExceptionStack(), 3000)));
                } else {
                    test.fail("断言失败: " + (cr.getAssertResults() != null ?
                            truncateStr(cr.getAssertResults(), 200) : "未知原因"));
                }
            } else {
                test.skip("跳过");
            }
        }

        extent.flush();

        // ExtentSparkReporter内部使用FileWriter，Windows中文环境默认GBK编码导致中文乱码
        // 此处读取原始字节后以UTF-8重新写入，确保浏览器正确显示中文
        fixExtentReportEncoding(reportPath);

        log.info("ExtentReports报告已生成: {}", reportPath);
        return reportPath;
    }

    @Override
    public void generateReports(String batchNo) {
        log.info("开始为批次号[{}]生成报告...", batchNo);
        int allureCount = generateAllureResults(batchNo);
        String extentPath = generateExtentReport(batchNo);
        log.info("批次号[{}]报告生成完成 - Allure结果:{}个, ExtentReport:{}", batchNo, allureCount, extentPath);
    }

    // ==================== Allure辅助方法 ====================

    private String mapAllureStatus(String status) {
        if (Constants.STATUS_PASS.equals(status)) return "passed";
        if (Constants.STATUS_FAIL.equals(status)) return "failed";
        if (Constants.STATUS_SKIP.equals(status)) return "skipped";
        return "broken";
    }

    private String mapStepStatus(String status) {
        if (Constants.STATUS_PASS.equals(status)) return "passed";
        if (Constants.STATUS_FAIL.equals(status)) return "failed";
        return "skipped";
    }

    private String buildAllureDescription(TestCaseResult cr) {
        StringBuilder sb = new StringBuilder();
        if (cr.getRequestMethod() != null && cr.getRequestUrl() != null) {
            sb.append("请求: ").append(cr.getRequestMethod()).append(" ").append(cr.getRequestUrl()).append("\n");
        }
        if (cr.getResponseStatusCode() != null) {
            sb.append("状态码: ").append(cr.getResponseStatusCode()).append("\n");
        }
        if (cr.getDurationMs() != null) {
            sb.append("耗时: ").append(cr.getDurationMs()).append("ms");
        }
        return sb.toString();
    }

    /**
     * 构建 Allure labels（分类标签，Allure报告必需）
     */
    private List<Map<String, String>> buildAllureLabels(String batchNo, String caseName, String hostname) {
        List<Map<String, String>> labels = new ArrayList<>();
        labels.add(label("suite", "批次: " + batchNo));
        labels.add(label("host", hostname));
        labels.add(label("thread", Thread.currentThread().getName()));
        labels.add(label("package", "com.test.platform"));
        labels.add(label("testClass", "TestCaseExecutor"));
        labels.add(label("testMethod", caseName != null ? caseName : "unknown"));
        labels.add(label("framework", "AI-Test-Platform"));
        return labels;
    }

    private Map<String, String> label(String name, String value) {
        Map<String, String> label = new LinkedHashMap<>();
        label.put("name", name);
        label.put("value", value);
        return label;
    }

    private Map<String, Object> buildAllureStep(String name, String status, long start, long stop) {
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("name", name);
        step.put("status", status);
        step.put("stage", "finished");
        step.put("start", start);
        step.put("stop", stop);
        return step;
    }

    /**
     * 构建 Allure 附件引用（source指向独立附件文件）
     */
    private Map<String, Object> buildAllureAttachmentFile(String name, String type, String sourceFileName) {
        Map<String, Object> attachment = new LinkedHashMap<>();
        attachment.put("name", name);
        attachment.put("type", type);
        attachment.put("source", sourceFileName);
        return attachment;
    }

    /**
     * 将附件内容写入独立文件，返回文件名
     */
    private String writeAttachmentFile(String batchDir, String resultUuid, String suffix, String content, String mimeType) {
        String ext = "application/json".equals(mimeType) ? ".json" : ".txt";
        String fileName = resultUuid + "-" + suffix + "-attachment" + ext;
        File attachFile = new File(batchDir, fileName);
        try {
            Files.writeString(attachFile.toPath(), content, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            log.error("写入Allure附件文件失败: {}", fileName, e);
        }
        return fileName;
    }

    private void writeJsonFile(File file, Map<String, Object> data, ObjectMapper mapper) throws IOException {
        try (FileWriter fw = new FileWriter(file, StandardCharsets.UTF_8)) {
            mapper.writerWithDefaultPrettyPrinter().writeValue(fw, data);
        }
    }

    // ==================== 通用辅助方法 ====================

    private long toEpochMilli(LocalDateTime dateTime) {
        if (dateTime == null) return Instant.now().toEpochMilli();
        return dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private String truncateStr(String str, int maxLen) {
        if (str == null) return "";
        return str.length() > maxLen ? str.substring(0, maxLen) + "...(截断)" : str;
    }

    private String getHostname() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "unknown";
        }
    }

    /**
     * 修复 ExtentReports HTML 文件编码：
     * ExtentSparkReporter内部使用 FileWriter（系统默认编码），Windows中文环境下为GBK，
     * 但HTML模板声明 charset=UTF-8，导致浏览器显示中文乱码。
     * 此方法以系统默认编码读取原始字节，再用UTF-8重写，确保编码一致。
     */
    private void fixExtentReportEncoding(String reportPath) {
        File reportFile = new File(reportPath);
        if (!reportFile.exists()) {
            return;
        }
        try {
            byte[] rawBytes = Files.readAllBytes(reportFile.toPath());
            // 先尝试UTF-8读取，检查是否有乱码特征(Unicode替换字符\ufffd)
            String content = new String(rawBytes, StandardCharsets.UTF_8);
            if (content.contains("\ufffd")) {
                // 存在乱码：说明文件是由系统默认编码(如GBK)写入的，用默认编码重新读取
                content = new String(rawBytes, java.nio.charset.Charset.defaultCharset());
            }
            // 确保HTML头部有UTF-8声明
            if (!content.contains("charset=\"UTF-8\"") && !content.contains("charset=UTF-8")) {
                content = content.replace("<head>", "<head>\n<meta charset=\"UTF-8\">");
            }
            Files.writeString(reportFile.toPath(), content, StandardCharsets.UTF_8);
            log.debug("ExtentReports HTML编码已修正为UTF-8: {}", reportPath);
        } catch (IOException e) {
            log.warn("修复ExtentReports编码失败: {}", e.getMessage());
        }
    }
}