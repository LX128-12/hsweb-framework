package org.hswebframework.web.crud.web;

import org.hswebframework.ezorm.rdb.exception.DuplicateKeyException;
import org.junit.Test;
import org.springframework.web.method.annotation.ExceptionHandlerMethodResolver;

import java.lang.reflect.Method;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

public class EasyOrmDuplicateKeyExceptionControllerAdviceTest {

    private final DuplicateKeyException exception =
        new DuplicateKeyException(false, Collections.emptyList(), new RuntimeException("duplicate key"));

    @Test
    public void shouldHandleEasyOrmDuplicateKeyInWebFlux() {
        System.out.println("[WebFlux error] input=" + exception.getClass().getSimpleName()
            + ", expected status=400, code=duplicate_key");
        Method handler = new ExceptionHandlerMethodResolver(CommonErrorControllerAdvice.class)
            .resolveMethodByThrowable(exception);
        ResponseMessage<Object> response = new CommonErrorControllerAdvice()
            .handleException(exception)
            .block();

        assertNotNull(handler);
        assertEquals(DuplicateKeyException.class, handler.getParameterTypes()[0]);
        assertNotNull(response);
        System.out.println("[WebFlux error] handler=" + handler.getDeclaringClass().getSimpleName()
            + "." + handler.getName() + ", status=" + response.getStatus()
            + ", code=" + response.getCode() + ", message=" + response.getMessage());
        assertDuplicateKeyResponse(response);
    }

    @Test
    public void shouldHandleEasyOrmDuplicateKeyInWebMvc() {
        Method handler = new ExceptionHandlerMethodResolver(CommonWebMvcErrorControllerAdvice.class)
            .resolveMethodByThrowable(exception);
        ResponseMessage<Object> response = new CommonWebMvcErrorControllerAdvice()
            .handleException(exception);

        assertNotNull(handler);
        assertEquals(DuplicateKeyException.class, handler.getParameterTypes()[0]);
        assertDuplicateKeyResponse(response);
    }

    private void assertDuplicateKeyResponse(ResponseMessage<?> response) {
        assertNotNull(response);
        assertEquals(400, response.getStatus());
        assertEquals("duplicate_key", response.getCode());
        assertNotNull(response.getMessage());
    }
}
