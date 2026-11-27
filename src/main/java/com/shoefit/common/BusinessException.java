package com.shoefit.common;

import lombok.Getter;

/** 사용자 입력 때문에 처리할 수 없는 요청. 422 로 응답한다. */
@Getter
public class BusinessException extends RuntimeException {
    private final String code;

    public BusinessException(String code, String message) {
        super(message);
        this.code = code;
    }
}
