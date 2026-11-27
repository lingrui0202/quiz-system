package com.lingrui.quiz.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 统一异常处理：让接口永远返回 Result 结构，而不是 Spring 默认的错误页。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleBadRequest(IllegalArgumentException e) {
        return Result.fail(e.getMessage());
    }

    /**
     * 参数类型不对，比如题号框里填了字母（?id=abc）、role=abc、limit=abc。
     * 不接这个异常的话会落到最下面的兜底分支，把英文的转换异常直接甩给用户。
     */
    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleTypeMismatch(
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException e) {
        String name = e.getName();
        return Result.fail("参数 " + name + " 的格式不对，请检查后重试");
    }

    /** 请求体不是合法 JSON（比如手工 curl 时少了个引号） */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleBadBody(Exception e) {
        return Result.fail("请求内容格式不对，需要合法的 JSON");
    }

    /** 路径写错/资源不存在，返回 404 而不是 500 */
    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<Void> handleNotFound(Exception e) {
        return Result.fail("接口不存在");
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<Void> handleOther(Exception e) {
        log.error("未处理的异常", e);
        return Result.fail("服务器内部错误：" + e.getMessage());
    }
}
