package com.test.platform.engine;

import io.qameta.allure.Allure;
import io.qameta.allure.Attachment;
import io.qameta.allure.Step;
import io.restassured.response.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testng.ITestContext;
import org.testng.ITestListener;
import org.testng.ITestResult;

/**
 * Allure + TestNG 集成监听器
 * 实现：步骤埋点、失败自动挂载请求响应日志、用例分类、优先级标签
 */
public class AllureTestNgListener implements ITestListener {

    private static final Logger log = LoggerFactory.getLogger(AllureTestNgListener.class);

    @Override
    public void onTestStart(ITestResult result) {
        log.info("========== 开始执行: {} ==========", result.getMethod().getMethodName());
        Allure.getLifecycle().updateTestCase(testResult ->
                testResult.setName(result.getMethod().getDescription()));
    }

    @Override
    public void onTestSuccess(ITestResult result) {
        log.info("========== 执行成功: {} ==========", result.getMethod().getMethodName());
        // 挂载成功的响应日志
        Object response = result.getAttribute("response");
        if (response != null) {
            attachResponse("成功响应", response.toString());
        }
    }

    @Override
    public void onTestFailure(ITestResult result) {
        log.error("========== 执行失败: {} ==========", result.getMethod().getMethodName());
        // 失败自动挂载请求报文、响应报文、异常堆栈
        Object requestBody = result.getAttribute("requestBody");
        if (requestBody != null) {
            attachRequest("失败-请求报文", requestBody.toString());
        }
        Object response = result.getAttribute("response");
        if (response != null) {
            attachResponse("失败-响应报文", response.toString());
        }
        if (result.getThrowable() != null) {
            attachException("异常堆栈", result.getThrowable());
        }
    }

    @Override
    public void onTestSkipped(ITestResult result) {
        log.warn("========== 跳过执行: {} ==========", result.getMethod().getMethodName());
    }

    @Override
    public void onStart(ITestContext context) {
        log.info("========== 测试套件开始执行 ==========");
        context.setAttribute("startTime", System.currentTimeMillis());
    }

    @Override
    public void onFinish(ITestContext context) {
        long startTime = (long) context.getAttribute("startTime");
        long duration = System.currentTimeMillis() - startTime;
        log.info("========== 测试套件执行完成，总耗时: {}ms ==========", duration);
        log.info("通过: {}, 失败: {}, 跳过: {}",
                context.getPassedTests().size(),
                context.getFailedTests().size(),
                context.getSkippedTests().size());
    }

    @Attachment(value = "{title}", type = "text/plain")
    private String attachRequest(String title, String content) {
        return content;
    }

    @Attachment(value = "{title}", type = "text/plain")
    private String attachResponse(String title, String content) {
        return content;
    }

    @Attachment(value = "{title}", type = "text/plain")
    private String attachException(String title, Throwable throwable) {
        StringBuilder sb = new StringBuilder();
        sb.append(throwable.getMessage()).append("\n");
        for (StackTraceElement element : throwable.getStackTrace()) {
            sb.append(element.toString()).append("\n");
        }
        return sb.toString();
    }
}