package com.shoefit.common;

/** 서버 자원(디스크 등)이 모자라 지금은 받을 수 없는 요청. 503 으로 응답한다. */
public class ServiceUnavailableException extends BusinessException {
    public ServiceUnavailableException(String code, String message) {
        super(code, message);
    }
}
