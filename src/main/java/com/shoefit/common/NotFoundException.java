package com.shoefit.common;

/** 없거나 내 것이 아닌 자원. 둘을 구분하지 않아야 남의 id 존재 여부가 새지 않는다. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
