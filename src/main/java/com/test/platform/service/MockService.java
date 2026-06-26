package com.test.platform.service;

import com.test.platform.dto.MockRuleDTO;
import java.util.List;

/**
 * Mock服务接口
 */
public interface MockService {

    /** 获取所有Mock规则 */
    List<MockRuleDTO> listRules();

    /** 新增Mock规则 */
    MockRuleDTO addRule(MockRuleDTO rule);

    /** 修改Mock规则 */
    MockRuleDTO updateRule(MockRuleDTO rule);

    /** 删除Mock规则 */
    void deleteRule(Long id);

    /** 重置所有Mock规则 */
    void resetAll();
}