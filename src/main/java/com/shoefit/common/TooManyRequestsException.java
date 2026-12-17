package com.shoefit.common;

/** 하루 한도 등 사용량 제한에 걸린 요청. 429 로 응답한다. */
public class TooManyRequestsException extends BusinessException {
    public TooManyRequestsException(String code, String message) {
        super(code, message);
    }
}
