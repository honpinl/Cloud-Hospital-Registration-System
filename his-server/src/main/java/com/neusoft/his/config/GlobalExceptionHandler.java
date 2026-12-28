package com.neusoft.his.config;

import com.neusoft.his.common.BusinessException;
import com.neusoft.his.common.RestBean;
import com.neusoft.his.support.MessageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** 统一异常响应：业务拒绝返回明确原因和下一步；未知异常不泄露堆栈（NFR-06）。 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final MessageService messageService;

    public GlobalExceptionHandler(MessageService messageService) {
        this.messageService = messageService;
    }

    @ExceptionHandler(BusinessException.class)
    public RestBean<Object> handleBusiness(BusinessException e) {
        return RestBean.fail(e.getStatus(), messageService.resolve(e.getMessageKey(), e.getArgs()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class,
            HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class, IllegalArgumentException.class})
    public RestBean<Object> handleBadRequest(Exception e) {
        return RestBean.fail(400, messageService.resolve("generic.badRequest"));
    }

    @ExceptionHandler(Exception.class)
    public RestBean<Object> handleUnexpected(Exception e) {
        log.error("Unhandled exception", e);
        return RestBean.fail(500, messageService.resolve("generic.systemError"));
    }
}
