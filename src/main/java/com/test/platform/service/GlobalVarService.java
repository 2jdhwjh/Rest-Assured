package com.test.platform.service;

import com.test.platform.entity.SysGlobalVar;
import java.util.List;
import java.util.Map;

/**
 * 全局变量服务接口
 */
public interface GlobalVarService {

    /** 根据环境获取所有变量 */
    List<SysGlobalVar> listByEnv(String envCode);

    /** 根据环境获取变量Map */
    Map<String, String> getVarMapByEnv(String envCode);

    /** 新增变量 */
    SysGlobalVar create(SysGlobalVar var);

    /** 更新变量 */
    SysGlobalVar update(SysGlobalVar var);

    /** 删除变量 */
    void delete(Long id);
}