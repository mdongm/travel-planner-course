package com.travel.common;

/**
 * 统一返回格式。前端所有接口都按这个结构解析：
 * { "code": 0, "message": "ok", "data": ... }
 * code=0 表示成功，其它值表示失败（前端只需要判断 code）。
 */
public class Result<T> {

    /** 0 成功；1000 参数错误；2000 未登录；3000 权限不足；4000 业务错误；5000 服务器异常 */
    private int code;
    private String message;
    private T data;

    public Result() {
    }

    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "ok", data);
    }

    public static <T> Result<T> ok() {
        return new Result<>(0, "ok", null);
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }
}
