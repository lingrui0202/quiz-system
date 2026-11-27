package com.lingrui.quiz.config;

import com.lingrui.quiz.web.LoginInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 把登录拦截器挂到 /api/** 上。
 *
 * 白名单只放三样：登录、用户端注册、数据库自检（自检接口在生产可以关掉）。
 * 其它一律要求带 token；管理员专属的路径在拦截器里判断。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final LoginInterceptor loginInterceptor;

    public WebConfig(LoginInterceptor loginInterceptor) {
        this.loginInterceptor = loginInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns(
                        "/api/**",
                        // 课堂兼容层那套扁平路径（9-x 笔记里的写法），之前漏在拦截器外面
                        "/users",
                        "/findUser",
                        "/register",
                        "/deleteById",
                        "/questions",
                        "/findQuestion",
                        "/addQuestion",
                        "/delQuestion",
                        "/getQuestion"
                )
                .excludePathPatterns(
                        "/api/auth/login",
                        "/api/db/ping",
                        "/error"
                );
    }
}
