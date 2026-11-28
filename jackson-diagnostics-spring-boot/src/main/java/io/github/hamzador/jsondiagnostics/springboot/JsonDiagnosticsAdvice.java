package io.github.hamzador.jsondiagnostics.springboot;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.github.hamzador.jsondiagnostics.DiagnosticCode;
import io.github.hamzador.jsondiagnostics.JsonDiagnostic;
import io.github.hamzador.jsondiagnostics.JsonDiagnostics;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
class JsonDiagnosticsAdvice {

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail handleUnreadableBody(HttpMessageNotReadableException exception) {
        JsonProcessingException jacksonFailure = findJacksonFailure(exception);
        if (jacksonFailure == null) {
            throw exception;
        }

        JsonDiagnostic diagnostic = JsonDiagnostics.explain(jacksonFailure);
        if (diagnostic.code() == DiagnosticCode.UNCLASSIFIED) {
            throw exception;
        }

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "The request body could not be read as JSON.");
        problem.setTitle("Invalid JSON request body");
        problem.setProperty("code", diagnostic.code().name());
        if (diagnostic.pointer() != null) {
            problem.setProperty("pointer", diagnostic.pointer());
        }
        return problem;
    }

    private static JsonProcessingException findJacksonFailure(Throwable exception) {
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable cause = exception.getCause(); cause != null && visited.add(cause);
                cause = cause.getCause()) {
            if (cause instanceof JsonProcessingException jacksonFailure) {
                return jacksonFailure;
            }
        }
        return null;
    }
}
