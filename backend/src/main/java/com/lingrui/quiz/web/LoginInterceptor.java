package com.lingrui.quiz.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lingrui.quiz.common.JwtService;
import com.lingrui.quiz.common.Result;
import com.lingrui.quiz.entity.User;
import com.lingrui.quiz.mapper.UserMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录拦截器：校验 Authorization: Bearer <token>，并把解析出的身份放进 request attribute。
 *
 * 放行规则：
 * - POST /api/auth/login   登录本身当然不用登录
 * - POST /api/users        用户端注册
 * - OPTIONS                CORS 预检（生产由 Nginx 处理，本地开发还要）
 *
 * 管理员专属：
 * - 除"注册"以外的 /api/users/**（用户管理）
 * - 题目/分类的写操作（POST / PUT / DELETE、以及 GET /delete）
 * 用户端只读的 /api/questions/quiz 任何已登录用户都能调。
 */
@Component
public class LoginInterceptor implements HandlerInterceptor {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final JwtService jwtService;
    private final UserMapper userMapper;

    public LoginInterceptor(JwtService jwtService, UserMapper userMapper) {
        this.jwtService = jwtService;
        this.userMapper = userMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String method = request.getMethod();
        String path = request.getRequestURI();

        if ("OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }
        if (path.equals("/api/auth/login")) {
            return true;
        }
        if ("POST".equalsIgnoreCase(method) && path.equals("/api/users")) {
            return true;
        }
        // 课堂兼容层的注册接口同样公开（用户端注册用）
        if ("POST".equalsIgnoreCase(method) && path.equals("/register")) {
            return true;
        }

        String header = request.getHeader("Authorization");
        String token = header != null && header.startsWith("Bearer ") ? header.substring(7).trim() : null;
        Claims claims = token == null ? null : jwtService.parseQuietly(token);
        if (claims == null) {
            write(response, 401, "未登录或登录已过期");
            return false;
        }
        // 令牌签名和有效期都对，还要确认账号仍然有效：
        // 用户被逻辑删除 → 查不到；密码被重置/修改 → 令牌里的指纹对不上。
        // 这两种情况下旧令牌都必须立刻作废，不能等到 12 小时过期。
        Long userId;
        try {
            userId = Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            write(response, 401, "登录信息不合法，请重新登录");
            return false;
        }
        User current = userMapper.findById(userId);
        if (current == null) {
            write(response, 401, "账号不存在或已被删除，请重新登录");
            return false;
        }
        String tokenTag = claims.get("pv", String.class);
        if (tokenTag == null || !tokenTag.equals(JwtService.passwordTag(current.getPasswordHash()))) {
            write(response, 401, "密码已修改，请重新登录");
            return false;
        }

        request.setAttribute("quizUser", claims);

        if (needsAdmin(method, path)) {
            Integer role = claims.get("role", Integer.class);
            if (role == null || role != User.ROLE_ADMIN) {
                write(response, 403, "只有管理员能操作");
                return false;
            }
        }
        return true;
    }

    private boolean needsAdmin(String method, String path) {
        if (path.startsWith("/api/users")) {
            return true; // 注册那一条上面已经放行
        }
        if (path.startsWith("/api/questions")) {
            if ("GET".equalsIgnoreCase(method)) {
                return path.equals("/api/questions/delete");
            }
            return true; // POST / PUT / DELETE 都是写
        }

        // ---- 课堂兼容层：用户数据和管理写操作都要管理员 ----
        if (path.equals("/users") || path.equals("/findUser")) {
            return true; // 会返回邮箱等用户信息
        }
        if (path.equals("/deleteById") || path.equals("/addQuestion") || path.equals("/delQuestion")) {
            return true; // 写操作
        }
        // /questions、/findQuestion 只读题目，/getQuestion 是答题取题：登录即可
        return false;
    }

    private void write(HttpServletResponse response, int status, String message) throws Exception {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(JSON.writeValueAsString(Result.fail(message)));
    }
}
