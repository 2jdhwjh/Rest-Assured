package com.test.platform.service.impl;

import com.test.platform.entity.SysGlobalVar;
import com.test.platform.mapper.SysGlobalVarMapper;
import com.test.platform.service.GlobalVarService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 全局变量服务实现
 */
@Service
public class GlobalVarServiceImpl implements GlobalVarService {

    @Autowired
    private SysGlobalVarMapper globalVarMapper;

    @Override
    public List<SysGlobalVar> listByEnv(String envCode) {
        return globalVarMapper.selectByEnvCode(envCode);
    }

    @Override
    public Map<String, String> getVarMapByEnv(String envCode) {
        List<SysGlobalVar> vars = globalVarMapper.selectByEnvCode(envCode);
        return vars.stream().collect(Collectors.toMap(SysGlobalVar::getVarName, SysGlobalVar::getVarValue, (v1, v2) -> v2));
    }

    @Override
    public SysGlobalVar create(SysGlobalVar var) {
        globalVarMapper.insert(var);
        return var;
    }

    @Override
    public SysGlobalVar update(SysGlobalVar var) {
        globalVarMapper.updateById(var);
        return globalVarMapper.selectById(var.getId());
    }

    @Override
    public void delete(Long id) {
        globalVarMapper.deleteById(id);
    }
}