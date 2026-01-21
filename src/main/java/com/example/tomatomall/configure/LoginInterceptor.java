package com.example.tomatomall.configure;

import com.example.tomatomall.exception.TomatoMallException;
import com.example.tomatomall.po.Account;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import com.example.tomatomall.util.TokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * @Author: DingXiaoyu
 * @Date: 0:17 2023/11/26
 * 这个类定制了一个登录的拦截器，
 * SpringBoot的拦截器标准为HandlerInterceptor接口，
 * 这个类实现了这个接口，表示是SpringBoot标准下的，
 * 在preHandle方法中，通过获取请求头Header中的token，
 * 判断了token是否合法，如果不合法则抛异常，
 * 合法则将用户信息存储到request的session中。
 */
@Component
public class LoginInterceptor implements HandlerInterceptor
{

    @Autowired
    TokenUtil tokenUtil;

    @Override
    public boolean preHandle(@org.springframework.lang.NonNull HttpServletRequest request,
                            @org.springframework.lang.NonNull HttpServletResponse response,
                            @org.springframework.lang.NonNull Object handler)
    {
        // 白名单路径的二次验证
        if (isWhitelistedRequest(request))
        {
            return true; // 放行白名单请求
        }

        // 其他所有请求强制检查Token
        String token = request.getHeader("token");
        if (token != null && tokenUtil.verifyToken(token))
        {
            Account account = tokenUtil.getAccount(token);

            // 刷新token过期时间（用户活跃时延长会话）
            tokenUtil.refreshToken(token);

            // 保持原有的 request/session 属性设置，兼容老代码
            request.getSession().setAttribute("currentUser", account);
            request.setAttribute("currentUser", account);
            request.setAttribute("userId", account.getId());
            request.setAttribute("username", account.getUsername());
            request.setAttribute("userRole", account.getRole());

            // 额外将这些属性写入 RequestContextHolder 的 RequestAttributes，
            // 确保 UserContext（通过 RequestContextHolder 访问）能读取到它们
            RequestAttributes reqAttrs = RequestContextHolder.getRequestAttributes();
            if (reqAttrs != null) {
                reqAttrs.setAttribute("currentUser", account, RequestAttributes.SCOPE_REQUEST);
                reqAttrs.setAttribute("userId", account.getId(), RequestAttributes.SCOPE_REQUEST);
                reqAttrs.setAttribute("username", account.getUsername(), RequestAttributes.SCOPE_REQUEST);
                reqAttrs.setAttribute("userRole", account.getRole(), RequestAttributes.SCOPE_REQUEST);
            } else {
                // 如果 RequestAttributes 为 null，打印日志以便排查（可能是异步/非HTTP线程）
                System.out.println("LoginInterceptor: RequestAttributes is null - RequestContextHolder not populated for this thread.");
            }

            // 简单调试日志，帮助定位 token / account 是否正确解析
            // System.out.println("LoginInterceptor: authenticated account id=" + account.getId() + ", username=" + account.getUsername() + ", role=" + account.getRole());
            return true;
        }
        else
        {
            System.out.println("Blocked by LoginInterceptor, path="
                           + request.getRequestURI()
                           + ", method=" + request.getMethod()
                           + ", reason=no or invalid token");
            throw TomatoMallException.notLogin();
        }
    }

    // 白名单逻辑集中管理
    private boolean isWhitelistedRequest(HttpServletRequest request) {
        String path = request.getRequestURI();
        String lowerPath = path == null ? "" : path.toLowerCase();
        String method = request.getMethod();

        // 在 isWhitelistedRequest 开头加入
        if ("/".equals(path) || "/index.html".equals(path) || "/error".equals(path)) {
            return true;
        }

        // 注册接口：POST /api/accounts
        if ("POST".equalsIgnoreCase(method) && "/api/accounts".equals(path)) {
            return true;
        }

        // 商品列表接口：GET /api/products（不包括商品详情 /api/products/{id}）
        if ("GET".equalsIgnoreCase(method) && "/api/products".equals(path)) {
            return true;
        }

        // 商品搜索接口：GET /api/products/search
        if ("GET".equalsIgnoreCase(method) && "/api/products/search".equals(path)) {
            return true;
        }

        // 热门推荐接口：GET /api/products/hot-recommend（允许游客访问）
        if ("GET".equalsIgnoreCase(method) && "/api/products/hot-recommend".equals(path)) {
            return true;
        }

        // 支付宝回调/回跳：路径大小写、前缀不敏感（/api 可有可无）
        if (lowerPath.contains("/orders/notify") || lowerPath.contains("/orders/returnurl")) {
            return true;
        }

        // Allow WebSocket / SockJS handshake paths (e.g. /ws, /ws/info, /api/ws/info)
        if (lowerPath.contains("/ws")) {
            return true;
        }

        // 论坛列表接口：GET /api/forums（不包括论坛详情 /api/forums/{id}）
        if ("GET".equalsIgnoreCase(method) && "/api/forums".equals(path)) {
            return true;
        }

        // 活跃论坛接口：GET /api/forums/active
        if ("GET".equalsIgnoreCase(method) && "/api/forums/active".equals(path)) {
            return true;
        }

        // 分页获取活跃论坛：GET /api/forums/active/page
        if ("GET".equalsIgnoreCase(method) && path.startsWith("/api/forums/active/page")) {
            return true;
        }

        // 分页获取全部论坛：GET /api/forums/page
        if ("GET".equalsIgnoreCase(method) && path.startsWith("/api/forums/page")) {
            return true;
        }

        // 搜索论坛：GET /api/forums/search
        if ("GET".equalsIgnoreCase(method) && path.startsWith("/api/forums/search")) {
            return true;
        }

        // 检查书籍是否存在论坛：GET /api/forums/book/{bookId}/exists
        if ("GET".equalsIgnoreCase(method) && path.matches("/api/forums/book/\\d+/exists")) {
            return true;
        }

        // 广告列表接口：GET /api/advertisements
        if ("GET".equalsIgnoreCase(method) && "/api/advertisements".equals(path)) {
            return true;
        }

        // 图片上传接口：POST /api/images（允许未登录用户上传，用于注册时上传头像等场景）
        if ("POST".equalsIgnoreCase(method) && "/api/images".equals(path)) {
            return true;
        }

        // 其他白名单规则可在此扩展
        return false;
    }
}

// 白名单逻辑集中管

