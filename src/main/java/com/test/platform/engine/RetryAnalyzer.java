package com.test.platform.engine;

import com.test.platform.common.Constants;
import org.testng.IRetryAnalyzer;
import org.testng.ITestResult;

/**
 * TestNG 失败重试分析器
 * 实现用例失败自动重试机制
 */
public class RetryAnalyzer implements IRetryAnalyzer {

    private int retryCount = 0;
    private static final int MAX_RETRY = 3;

    @Override
    public boolean retry(ITestResult result) {
        if (retryCount < MAX_RETRY) {
            retryCount++;
            result.setAttribute("retryCount", retryCount);
            return true;
        }
        return false;
    }

    /**
     * 重置重试计数
     */
    public void reset() {
        retryCount = 0;
    }
}