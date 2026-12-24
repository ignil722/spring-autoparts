package ru.mivlgu.terekhov.autoparts.shop;

import java.io.IOException;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;

/** Преобразует ошибки сервиса и привязки полей в ответы JSON либо страницу с объяснением. */
@ControllerAdvice
class WebErrors {
    private static final Logger LOG = LoggerFactory.getLogger(WebErrors.class);

    @ModelAttribute("isCustomer")
    boolean customer(HttpServletRequest request) {
        return request.isUserInRole("CUSTOMER");
    }

    @ModelAttribute("isAdmin")
    boolean admin(HttpServletRequest request) {
        return request.isUserInRole("ADMIN");
    }

    @ExceptionHandler(ShopException.class)
    Object shop(ShopException e, HttpServletRequest request) {
        return render(e.status(), e.getMessage(), request);
    }

    @ExceptionHandler({BindException.class, MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    Object invalid(HttpServletRequest request) {
        return render(HttpStatus.BAD_REQUEST, "Проверьте значения полей", request);
    }

    @ExceptionHandler(IOException.class)
    Object export(IOException error, HttpServletRequest request, jakarta.servlet.http.HttpServletResponse response) throws IOException {
        if (response.isCommitted()) throw error;
        LOG.error("Не удалось сформировать отчёт", error);
        return render(HttpStatus.INTERNAL_SERVER_ERROR, "Не удалось сформировать отчёт", request);
    }

    private Object render(HttpStatus status, String message, HttpServletRequest request) {
        if ("inline".equals(request.getHeader("X-Shop")) || request.getServletPath().startsWith("/api/") || request.getRequestURI().startsWith("/api/")) {
            return ResponseEntity.status(status).body(Map.of("status", status.value(), "message", message));
        }
        return new ModelAndView("problem", Map.of(
                "message", message, "status", status.value(),
                "isCustomer", customer(request), "isAdmin", admin(request)), status);
    }
}

