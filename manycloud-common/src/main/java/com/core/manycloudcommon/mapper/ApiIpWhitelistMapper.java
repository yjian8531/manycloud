package com.core.manycloudcommon.mapper;

import com.core.manycloudcommon.entity.ApiIpWhitelist;

import java.util.List;

public interface ApiIpWhitelistMapper {

    /** 查所有启用中的白名单IP(status=0) */
    List<ApiIpWhitelist> selectEnabledAll();
}
