package com.core.manycloudcommon.entity;

import java.util.Date;

/**
 * /rdcy/sequential/ 开放接口拦截日志（IP白名单拒绝/私钥校验失败）
 */
public class ApiIpBlockLog {

    private Integer id;

    /** 被拦截的IP */
    private String ip;

    /** 请求路径 */
    private String uri;

    /** 请求方法 */
    private String method;

    /** 请求UA */
    private String userAgent;

    /** 拦截原因：ip_not_allowed / missing_private_key / invalid_private_key */
    private String reason;

    /** 拦截时间 */
    private Date createTime;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getIp() {
        return ip;
    }

    public void setIp(String ip) {
        this.ip = ip == null ? null : ip.trim();
    }

    public String getUri() {
        return uri;
    }

    public void setUri(String uri) {
        this.uri = uri == null ? null : uri.trim();
    }

    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method == null ? null : method.trim();
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent == null ? null : userAgent.trim();
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason == null ? null : reason.trim();
    }

    public Date getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Date createTime) {
        this.createTime = createTime;
    }
}
