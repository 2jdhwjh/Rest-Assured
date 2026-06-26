package com.test.platform.service;

import com.test.platform.vo.AiEvaluateResultVO;

/**
 * AI智能评估服务
 * 在测试执行完成后，使用大模型对执行结果进行语义级质量评估
 *
 * <p>核心能力：</p>
 * <ul>
 *   <li>假阳性检测：状态码200但实际数据错误/不完整</li>
 *   <li>假阴性检测：状态码非200但符合测试预期（如反向用例）</li>
 *   <li>业务正确性：响应内容是否符合业务语义</li>
 *   <li>质量评分：0-100分综合评估</li>
 *   <li>改进建议：AI生成的测试优化建议</li>
 * </ul>
 */
public interface AiEvaluateService {

    /**
     * 评估指定批次的测试执行结果
     *
     * @param batchNo   执行批次号
     * @param modelCode AI模型标识
     * @return AI评估结果
     */
    AiEvaluateResultVO evaluateBatch(String batchNo, String modelCode);

    /**
     * 评估指定接口的所有执行结果
     *
     * @param apiDocId  接口文档ID
     * @param modelCode AI模型标识
     * @return AI评估结果
     */
    AiEvaluateResultVO evaluateByApiDoc(Long apiDocId, String modelCode);
}
