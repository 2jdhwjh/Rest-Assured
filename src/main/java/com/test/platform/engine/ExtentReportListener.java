package com.test.platform.engine;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.aventstack.extentreports.reporter.configuration.Theme;
import org.testng.*;
import org.testng.xml.XmlSuite;

import java.util.List;
import java.util.Map;

/**
 * ExtentReports 报告监听器
 * 实现：可视化统计概览、用例详情、失败高亮
 */
public class ExtentReportListener implements IReporter {

    private ExtentReports extent;

    @Override
    public void generateReport(List<XmlSuite> xmlSuites, List<ISuite> suites, String outputDirectory) {
        ExtentSparkReporter sparkReporter = new ExtentSparkReporter(outputDirectory + "/extent-report.html");
        sparkReporter.config().setTheme(Theme.STANDARD);
        sparkReporter.config().setDocumentTitle("AI测试平台 - 测试报告");
        sparkReporter.config().setReportName("自动化测试执行报告");
        sparkReporter.config().setTimeStampFormat("yyyy-MM-dd HH:mm:ss");

        extent = new ExtentReports();
        extent.attachReporter(sparkReporter);
        extent.setSystemInfo("平台", "AI测试平台 v1.0.0");
        extent.setSystemInfo("环境", System.getProperty("test.env", "dev"));

        for (ISuite suite : suites) {
            Map<String, ISuiteResult> suiteResults = suite.getResults();
            for (ISuiteResult suiteResult : suiteResults.values()) {
                ITestContext testContext = suiteResult.getTestContext();
                buildTestNodes(testContext);
            }
        }

        extent.flush();
    }

    private void buildTestNodes(ITestContext testContext) {
        // 通过的用例
        for (ITestResult result : testContext.getPassedTests().getAllResults()) {
            ExtentTest test = extent.createTest(result.getMethod().getMethodName());
            test.assignCategory(testContext.getName());
            test.log(Status.PASS, "测试通过");
            if (result.getAttribute("response") != null) {
                test.info("响应: " + result.getAttribute("response").toString());
            }
        }

        // 失败的用例
        for (ITestResult result : testContext.getFailedTests().getAllResults()) {
            ExtentTest test = extent.createTest(result.getMethod().getMethodName());
            test.assignCategory(testContext.getName());
            if (result.getThrowable() != null) {
                test.log(Status.FAIL, result.getThrowable());
            }
            if (result.getAttribute("requestBody") != null) {
                test.info("请求: " + result.getAttribute("requestBody").toString());
            }
            if (result.getAttribute("response") != null) {
                test.info("响应: " + result.getAttribute("response").toString());
            }
        }

        // 跳过的用例
        for (ITestResult result : testContext.getSkippedTests().getAllResults()) {
            ExtentTest test = extent.createTest(result.getMethod().getMethodName());
            test.assignCategory(testContext.getName());
            test.log(Status.SKIP, "用例跳过");
        }
    }
}