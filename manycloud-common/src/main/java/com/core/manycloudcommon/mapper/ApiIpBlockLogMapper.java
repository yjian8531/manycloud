package com.core.manycloudcommon.mapper;

import org.apache.ibatis.annotations.Param;

/**
 * /rdcy/sequential/ 开放接口拦截日志
 */
public interface ApiIpBlockLogMapper {

    /** 插入一条拦截日志（param=请求body） */
    int insert(@Param("ip") String ip, @Param("uri") String uri, @Param("method") String method,
               @Param("userAgent") String userAgent, @Param("reason") String reason, @Param("param") String param);
}
