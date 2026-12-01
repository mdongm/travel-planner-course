package com.travel.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理。
 * 好处：Controller 里不用写 try-catch，出错统一变成 JSON 返回。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 业务异常：是我们自己 throw 的，属于「可以告诉用户」的错误 */
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBiz(BizException e) {
        return Result.fail(e.getCode(), e.getMessage());
    }

    /** 参数格式错误，比如该传数字的地方传了文字 */
    @ExceptionHandler(IllegalArgumentException.class)
    public Result<Void> handleIllegal(IllegalArgumentException e) {
        return Result.fail(1000, "参数不正确：" + e.getMessage());
    }

    /**
     * 提交的 JSON 解析不了：字段类型对不上（比如天数传了 "x"）、日期写得不是 yyyy-MM-dd。
     * 这些是我们自己该拦住的情况，不该让用户看到「服务器内部错误」。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleBadJson(HttpMessageNotReadableException e) {
        log.warn("请求体解析失败：{}", e.getMessage());
        return Result.fail(1000, "提交的数据格式不对。日期请写成 2026-12-01 这样，天数和人数请填数字。");
    }

    /** 地址栏里的参数类型不对，比如 /api/plans/abc 这种 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return Result.fail(1000, "参数 " + e.getName() + " 的格式不对：" + e.getValue());
    }

    /** 缺少必填参数 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParam(MissingServletRequestParameterException e) {
        return Result.fail(1000, "缺少参数：" + e.getParameterName());
    }

    /** 访问了不存在的接口 / 静态资源：返回 404，别当成服务器崩了 */
    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Result<Void> handleNotFound(NoResourceFoundException e) {
        return Result.fail(1004, "接口或页面不存在：" + e.getResourcePath());
    }

    /** 其它没预料到的异常：记日志，返回统一提示，不把堆栈抛给前端 */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleOther(Exception e) {
        log.error("未处理的异常", e);
        return Result.fail(5000, "服务器内部错误，请稍后再试");
    }
}
