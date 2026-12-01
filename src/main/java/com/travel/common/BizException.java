package com.travel.common;

/**
 * 业务异常。
 * 只要在 Service 里 throw new BizException("内容不对"), 前端就会收到
 * { "code": 4000, "message": "内容不对" }，不用每层都写 try-catch。
 */
public class BizException extends RuntimeException {

    private final int code;

    public BizException(String message) {
        this(4000, message);
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
