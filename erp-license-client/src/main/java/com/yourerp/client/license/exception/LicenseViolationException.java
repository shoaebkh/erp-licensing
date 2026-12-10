package com.yourerp.client.license.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.FORBIDDEN)
public class LicenseViolationException extends RuntimeException {
    public LicenseViolationException(String message) {
        super(message);
    }
}
