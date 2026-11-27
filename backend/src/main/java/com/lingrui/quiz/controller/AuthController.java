package com.lingrui.quiz.controller;

import com.lingrui.quiz.common.JwtService;
import com.lingrui.quiz.common.Result;
import com.lingrui.quiz.entity.User;
import com.lingrui.quiz.service.UserService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 登录相关。
 *
 * 两个入口共用一套逻辑：
 * - 用户端登录：成功即可，拿到 token 去做题
 * - 管理端登录：成功之后前端还要看返回的 role，不是管理员就不许进
 *   （真正的把关在后端 LoginInterceptor 里，前端那个只是体验）
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final JwtService jwtService;

    public AuthController(UserService userService, JwtService jwtService) {
        this.userService = userService;
        this.jwtService = jwtService;
    }

    /**
     * 登录。
     * scope=admin 表示"从管理端登录"：后端要自己把关，普通用户一律拒绝，
     * 返回消息按课程要求写成 invalid account（前端只负责显示，不能替代这里的判断）。
     * scope=user（默认）是用户端登录，普通用户和管理员都能进。
     */
    @PostMapping("/login")
    public Result<LoginResult> login(@RequestBody LoginForm form,
                                     @RequestParam(defaultValue = "user") String scope) {
        User user = userService.login(form.username(), form.password());
        int role = roleOf(user);

        if ("admin".equalsIgnoreCase(scope) && role != User.ROLE_ADMIN) {
            throw new IllegalArgumentException("invalid account：该账号不是管理员，不能登录管理端");
        }

        String token = jwtService.issue(user.getId(), user.getUsername(), role, user.getPasswordHash());
        return Result.ok(new LoginResult(token, user.getId(), user.getUsername(), role));
    }

    /** 前端刷新页面后用它确认 token 还有效、顺便拿到当前身份 */
    @GetMapping("/me")
    public Result<LoginResult> me(@RequestAttribute("quizUser") Claims claims) {
        Long id = Long.valueOf(claims.getSubject());
        String username = claims.get("username", String.class);
        Integer role = claims.get("role", Integer.class);
        return Result.ok(new LoginResult(null, id, username, role == null ? 0 : role));
    }

    private int roleOf(User user) {
        return user.getUserRole() == null ? User.ROLE_USER : user.getUserRole();
    }

    public record LoginForm(String username, String password) {
    }

    /** token 只在登录时返回；/me 里为 null，避免把旧 token 又发一遍 */
    public record LoginResult(String token, Long id, String username, int role) {
    }
}
