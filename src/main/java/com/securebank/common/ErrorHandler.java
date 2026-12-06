package com.securebank.common;

import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Returns errors in the standard RFC 9457 "problem detail" JSON format. */
@RestControllerAdvice
class ErrorHandler extends ResponseEntityExceptionHandler {}
