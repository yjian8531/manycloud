package com.core.manycloudservice.filter;

import com.core.manycloudcommon.entity.ApiIpWhitelist;
import com.core.manycloudcommon.entity.SpecialUserKey;
import com.core.manycloudcommon.entity.UserInfo;
import com.core.manycloudcommon.mapper.ApiIpBlockLogMapper;
import com.core.manycloudcommon.mapper.ApiIpWhitelistMapper;
import com.core.manycloudcommon.mapper.SpecialUserKeyMapper;
import com.core.manycloudcommon.mapper.UserInfoMapper;
import com.core.manycloudcommon.utils.ResultMessage;
import com.core.manycloudcommon.utils.StringUtils;
import lombok.extern.slf4j.Slf4j;
import net.sf.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * /rdcy/sequential/** 开放接口鉴权拦截器
 * 1. IP白名单校验(t_api_ip_whitelist，每次实时查库)
 * 2. 通过请求头 X-Private-Key 校验特殊用户(user.type=4)，通过后把 userId 放到 request 属性 specialUserId 上
 */
@Slf4j
@Component
public class SpecialKeyInterceptor implements HandlerInterceptor {

    /** 特殊用户类型(type=4) */
    public static final int SPECIAL_USER_TYPE = 4;

    /** 私钥请求头名 */
    public static final String HEADER_PRIVATE_KEY = "X-Private-Key";

    /** 放进 request 属性的 userId 键 */
    public static final String ATTR_SPECIAL_USER_ID = "specialUserId";

    @Autowired
    private SpecialUserKeyMapper specialUserKeyMapper;

    @Autowired
    private UserInfoMapper userInfoMapper;

    @Autowired
    private ApiIpWhitelistMapper apiIpWhitelistMapper;

    @Autowired
    private ApiIpBlockLogMapper apiIpBlockLogMapper;

    /** 拦截日志异步落库线程池（拒绝路径不阻塞请求线程，挂了也不影响拦截本身） */
    private static final ExecutorService BLOCK_LOG_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "api-block-log");
        t.setDaemon(true);
        return t;
    });

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object o) throws Exception {

        // 1. IP白名单校验
        String ip = getClientIp(request);
        if(!isIpAllowed(ip)){
            log.warn("/rdcy/sequential/ IP白名单拦截, ip={}", ip);
            saveBlockLog(new RequestWrapper(request), ip, "ip_not_allowed");
            return reject(response, "ip_not_allowed");
        }

        // 2. 私钥校验
        String privateKey = request.getHeader(HEADER_PRIVATE_KEY);

        if(StringUtils.isEmpty(privateKey)){
            saveBlockLog(new RequestWrapper(request), ip, "missing_private_key");
            return reject(response, "missing_private_key");
        }

        // 查启用中的私钥记录(status=0)
        SpecialUserKey key = specialUserKeyMapper.selectByPrivateKey(privateKey);
        if(key == null){
            saveBlockLog(new RequestWrapper(request), ip, "invalid_private_key");
            return reject(response, "invalid_private_key");
        }

        // 校验对应用户存在且为特殊用户(type=4)
        UserInfo userInfo = userInfoMapper.selectById(key.getUserId());
        if(userInfo == null || userInfo.getType() == null || userInfo.getType() != SPECIAL_USER_TYPE){
            saveBlockLog(new RequestWrapper(request), ip, "invalid_private_key");
            return reject(response, "invalid_private_key");
        }

        // 通过：把 userId 放到 request 上，controller 取用
        request.setAttribute(ATTR_SPECIAL_USER_ID, userInfo.getUserId());
        return true;
    }

    /**
     * 统一返回鉴权失败
     */
    private boolean reject(HttpServletResponse response, String msg) throws Exception {
        response.setContentType("application/json;charset=UTF-8");
        ServletOutputStream out = response.getOutputStream();
        ResultMessage result = new ResultMessage("2011", msg);
        out.print(JSONObject.fromObject(result).toString());
        return false;
    }

    /**
     * 拦截日志异步落库（单线程池，落库失败只记日志不影响拒绝）
     * 传RequestWrapper是为了body可重复读（拦截器读过后controller还能再读）
     */
    private void saveBlockLog(HttpServletRequest request, String ip, String reason) {
        final String uri = request.getRequestURI();
        final String method = request.getMethod();
        String ua = request.getHeader("User-Agent");
        final String userAgent = ua != null && ua.length() > 490 ? ua.substring(0, 490) : ua;
        String paramStr = "";
        try {
            if(request instanceof RequestWrapper){
                paramStr = ((RequestWrapper) request).getBodyString();
            }
        } catch (Exception ignored) {
        }
        final String param = paramStr;
        BLOCK_LOG_EXECUTOR.execute(() -> {
            try {
                log.warn("/rdcy/sequential/ 拦截详情, ip={}, uri={}, method={}, ua={}, reason={}, param={}",
                        ip, uri, method, userAgent, reason, param);
                apiIpBlockLogMapper.insert(ip, uri, method, userAgent, reason, param);
            } catch (Exception e) {
                log.error("/rdcy/sequential/ 拦截日志落库失败, ip={}, reason={}, err={}", ip, reason, e.getMessage());
            }
        });
    }

    /**
     * IP是否在白名单内(实时查库)
     */
    private boolean isIpAllowed(String ip) {
        List<ApiIpWhitelist> list = apiIpWhitelistMapper.selectEnabledAll();
        for (ApiIpWhitelist item : list) {
            if (item.getIp().equals(ip)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 取客户端真实IP(与BaseController.getIp逻辑一致)
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("x-forwarded-for");
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 多级代理时取第一个
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
