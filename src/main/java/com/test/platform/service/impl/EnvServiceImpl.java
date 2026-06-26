package com.test.platform.service.impl;

import com.test.platform.entity.SysEnv;
import com.test.platform.mapper.SysEnvMapper;
import com.test.platform.service.EnvService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 环境配置服务实现
 */
@Service
public class EnvServiceImpl implements EnvService {

    @Autowired
    private SysEnvMapper sysEnvMapper;

    @Override
    public List<SysEnv> listAll() {
        return sysEnvMapper.selectList(null);
    }

    @Override
    public SysEnv getByEnvCode(String envCode) {
        return sysEnvMapper.selectByEnvCode(envCode);
    }

    @Override
    public SysEnv create(SysEnv env) {
        sysEnvMapper.insert(env);
        return env;
    }

    @Override
    public SysEnv update(SysEnv env) {
        sysEnvMapper.updateById(env);
        return sysEnvMapper.selectById(env.getId());
    }

    @Override
    public void delete(Long id) {
        sysEnvMapper.deleteById(id);
    }
}