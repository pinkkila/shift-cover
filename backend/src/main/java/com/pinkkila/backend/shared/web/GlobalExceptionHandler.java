package com.pinkkila.backend.shared.web;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;

/**
 * Turns every exception into a ProblemDetail (RFC 9457) built from {@link ProblemType}. The base class handles
 * Spring MVC's own exceptions (unreadable body, no resource, wrong method, ...) and passes them to
 * {@link #handleExceptionInternal}; anything else reaches the catch-all.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** One entry of {@code errors[]}. It never holds the rejected value, so input is never echoed back. */
    public record ValidationError(@Nullable String field, String code, @Nullable String message) {
    }

    /** Anything the more specific handlers don't catch. Its message, SQL or stack trace go to the log only. */
    @ExceptionHandler(Exception.class)
    public @Nullable ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        return handleExceptionInternal(ex, null, new HttpHeaders(), HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    /**
     * Every response from the base class and from the catch-all passes through here. The headers stay (e.g.
     * {@code Allow} on a 405), and the body is replaced with ours.
     */
    @Override
    protected @Nullable ResponseEntity<Object> handleExceptionInternal(
            Exception ex, @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        ProblemType type = problemType(ex, statusCode);
        logFailure(type, ex, request);
        ProblemDetail problem = problem(type, detail(type));
        if (type == ProblemType.VALIDATION_FAILED) {
            problem.setProperty("errors", validationErrors(ex));
        }
        // The base class still skips an already committed response and records 5xx errors for observability.
        return super.handleExceptionInternal(ex, problem, headers, type.status(), request);
    }

    /** The one place that builds an error body, so type, code, status and title always come from one ProblemType. */
    private static ProblemDetail problem(ProblemType type, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(type.status(), detail);
        problem.setType(type.typeUri());
        problem.setTitle(type.title());
        problem.setProperty("code", type.code());
        problem.setProperty("errorId", errorId());
        return problem;
    }

    /**
     * The base class has already chosen the status; this picks the catalogue entry for it. A 4xx or 5xx that the
     * catalogue doesn't name (406, 413, 503, ...) becomes MALFORMED_REQUEST or INTERNAL_ERROR (decision 9).
     */
    private static ProblemType problemType(Exception ex, HttpStatusCode status) {
        if (status.is5xxServerError()) {
            return ProblemType.INTERNAL_ERROR;
        }
        if (ex instanceof MethodArgumentNotValidException || ex instanceof HandlerMethodValidationException) {
            return ProblemType.VALIDATION_FAILED;
        }
        return switch (status.value()) {
            case 404 -> ProblemType.NOT_FOUND;
            case 405 -> ProblemType.METHOD_NOT_ALLOWED;
            case 415 -> ProblemType.UNSUPPORTED_MEDIA_TYPE;
            // Malformed JSON, an unknown field or enum value, a wrong parameter type, a missing parameter, ...
            default -> ProblemType.MALFORMED_REQUEST;
        };
    }

    /** Always our own text: ex.getMessage() can name Java classes, SQL or the user's input. */
    private static String detail(ProblemType type) {
        return switch (type) {
            case VALIDATION_FAILED -> "Tarkista lomakkeen tiedot.";
            case MALFORMED_REQUEST -> "Pyynnön muoto on virheellinen.";
            case NOT_FOUND -> "Pyydettyä osoitetta ei löytynyt.";
            case METHOD_NOT_ALLOWED -> "Osoite ei tue tätä HTTP-metodia.";
            case UNSUPPORTED_MEDIA_TYPE -> "Lähetä pyynnön runko JSON-muodossa.";
            case INTERNAL_ERROR -> "Odottamaton virhe. Virhetunnus: " + errorId();
            // Not produced from Spring MVC's exceptions: the domain handlers write their own detail.
            case VERSION_CONFLICT, ABSENCE_EXISTS, SCHEDULE_CONFLICT, DATA_CONFLICT, RULE_VIOLATION -> type.title();
        };
    }

    private static List<ValidationError> validationErrors(Exception ex) {
        return switch (ex) {
            case MethodArgumentNotValidException e -> e.getBindingResult().getFieldErrors().stream()
                    .map(error -> new ValidationError(error.getField(), constraint(error), error.getDefaultMessage()))
                    .toList();
            case HandlerMethodValidationException e -> e.getParameterValidationResults().stream()
                    .flatMap(result -> result.getResolvableErrors().stream()
                            .map(error -> new ValidationError(
                                    error instanceof FieldError fieldError
                                            ? fieldError.getField()
                                            : result.getMethodParameter().getParameterName(),
                                    constraint(error),
                                    error.getDefaultMessage())))
                    .toList();
            default -> List.of();
        };
    }

    /** The constraint's simple name, e.g. NotNull: Spring lists it as the last, most general message code. */
    private static String constraint(MessageSourceResolvable error) {
        String[] codes = error.getCodes();
        return codes != null && codes.length > 0 ? codes[codes.length - 1] : "Invalid";
    }

    /** The request ID from RequestIdFilter, so a reported error can be found in the logs. */
    private static @Nullable String errorId() {
        return MDC.get(RequestIdFilter.MDC_KEY);
    }

    private static void logFailure(ProblemType type, Exception ex, WebRequest request) {
        // The undecoded URI: an encoded line break stays as %0A and can't split the log line.
        String path = request instanceof ServletWebRequest servletRequest
                ? servletRequest.getRequest().getRequestURI()
                : "";
        if (type.status().is5xxServerError()) {
            log.error("request.failed code={} path={}", type.code(), path, ex);
        } else {
            log.debug("request.rejected code={} path={}", type.code(), path);
        }
    }

}
