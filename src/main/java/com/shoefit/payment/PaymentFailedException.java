package com.shoefit.payment;

import com.shoefit.common.BusinessException;

public class PaymentFailedException extends BusinessException {
    public PaymentFailedException(String message) {
        super("PAYMENT_FAILED", message);
    }
}
