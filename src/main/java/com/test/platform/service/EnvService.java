package com.test.platform.service;

import com.test.platform.entity.SysEnv;
import java.util.List;

/**
 * 环境配置服务接口
 */
public interface EnvService {

    List<SysEnv> listAll();

    SysEnv getByEnvCode(String envCode);

    SysEnv create(SysEnv env);

    SysEnv update(SysEnv env);

    void delete(Long id);
}