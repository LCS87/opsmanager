package com.opsmanager.shared.presentation.error;

import com.opsmanager.shared.application.exception.AccountLockedException;
import com.opsmanager.shared.application.exception.BusinessRuleException;
import com.opsmanager.shared.application.exception.ConflictException;
import com.opsmanager.shared.application.exception.InvalidCredentialsException;
import com.opsmanager.shared.application.exception.ResourceNotFoundException;
import com.opsmanager.shared.application.exception.ServiceUnavailableException;
import com.opsmanager.shared.application.exception.TooManyRequestsException;
import com.opsmanager.shared.application.exception.UnauthenticatedException;
import com.opsmanager.shared.application.exception.UnprocessableEntityException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Tradução centralizada de exceções para RFC 9457 (ProblemDetail) com os campos extras {@code
 * code}, {@code traceId} e, em erros de validação, {@code errors}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String INVALID_FIELDS_DETAIL = "Um ou mais campos estão inválidos.";

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<FieldViolation> errors =
                ex.getBindingResult().getFieldErrors().stream()
                        .sorted(
                                Comparator.comparing(FieldError::getField)
                                        .thenComparing(error ->
                                                Objects.requireNonNullElse(
                                                        error.getDefaultMessage(), "")))
                        .map(error ->
                                new FieldViolation(
                                        error.getField(),
                                        Objects.requireNonNullElse(
                                                error.getDefaultMessage(), "valor inválido")))
                        .toList();
        return validationResponse(errors, request);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<ProblemDetail> handleHandlerMethodValidation(
            HandlerMethodValidationException ex, HttpServletRequest request) {
        List<FieldViolation> errors = new ArrayList<>();
        ex.getParameterValidationResults()
                .forEach(result -> {
                    String field =
                            Objects.requireNonNullElse(
                                    result.getMethodParameter().getParameterName(), "parâmetro");
                    result.getResolvableErrors()
                            .forEach(error ->
                                    errors.add(
                                            new FieldViolation(
                                                    field,
                                                    Objects.requireNonNullElse(
                                                            error.getDefaultMessage(),
                                                            "valor inválido"))));
                });
        errors.sort(
                Comparator.comparing(FieldViolation::field).thenComparing(FieldViolation::message));
        return validationResponse(errors, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ProblemDetail> handleConstraintViolation(
            ConstraintViolationException ex, HttpServletRequest request) {
        List<FieldViolation> errors =
                ex.getConstraintViolations().stream()
                        .map(violation ->
                                new FieldViolation(
                                        lastPathNode(violation),
                                        Objects.requireNonNullElse(
                                                violation.getMessage(), "valor inválido")))
                        .sorted(
                                Comparator.comparing(FieldViolation::field)
                                        .thenComparing(FieldViolation::message))
                        .toList();
        return validationResponse(errors, request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<ProblemDetail> handleNotFound(
            ResourceNotFoundException ex, HttpServletRequest request) {
        return respond(ErrorCode.RESOURCE_NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler(BusinessRuleException.class)
    ResponseEntity<ProblemDetail> handleBusinessRule(
            BusinessRuleException ex, HttpServletRequest request) {
        return respond(ErrorCode.BUSINESS_RULE_VIOLATION, ex.getMessage(), request);
    }

    @ExceptionHandler(ConflictException.class)
    ResponseEntity<ProblemDetail> handleConflict(ConflictException ex, HttpServletRequest request) {
        return respond(ErrorCode.CONFLICT, ex.getMessage(), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {
        return respond(
                ErrorCode.ACCESS_DENIED,
                "Você não tem permissão para realizar esta operação.",
                request);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    ResponseEntity<ProblemDetail> handleInvalidCredentials(
            InvalidCredentialsException ex, HttpServletRequest request) {
        return respond(ErrorCode.INVALID_CREDENTIALS, ex.getMessage(), request);
    }

    @ExceptionHandler(UnauthenticatedException.class)
    ResponseEntity<ProblemDetail> handleUnauthenticated(
            UnauthenticatedException ex, HttpServletRequest request) {
        return respond(ErrorCode.UNAUTHENTICATED, ex.getMessage(), request);
    }

    @ExceptionHandler(AccountLockedException.class)
    ResponseEntity<ProblemDetail> handleAccountLocked(
            AccountLockedException ex, HttpServletRequest request) {
        return respond(ErrorCode.ACCOUNT_LOCKED, ex.getMessage(), request);
    }

    @ExceptionHandler(TooManyRequestsException.class)
    ResponseEntity<ProblemDetail> handleTooManyRequests(
            TooManyRequestsException ex, HttpServletRequest request) {
        return respond(ErrorCode.TOO_MANY_REQUESTS, ex.getMessage(), request);
    }

    @ExceptionHandler(UnprocessableEntityException.class)
    ResponseEntity<ProblemDetail> handleUnprocessableEntity(
            UnprocessableEntityException ex, HttpServletRequest request) {
        return respond(ErrorCode.UNPROCESSABLE_ENTITY, ex.getMessage(), request);
    }

    @ExceptionHandler(ServiceUnavailableException.class)
    ResponseEntity<ProblemDetail> handleServiceUnavailable(
            ServiceUnavailableException ex, HttpServletRequest request) {
        log.warn(
                "Dependência indisponível (path={}): {}", request.getRequestURI(), ex.getMessage());
        return respond(ErrorCode.SERVICE_UNAVAILABLE, ex.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ProblemDetail> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        String field = Objects.requireNonNullElse(ex.getName(), "parâmetro");
        return validationResponse(List.of(new FieldViolation(field, "valor inválido")), request);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<ProblemDetail> handleMissingParameter(
            MissingServletRequestParameterException ex, HttpServletRequest request) {
        return validationResponse(
                List.of(new FieldViolation(ex.getParameterName(), "parâmetro obrigatório")),
                request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ProblemDetail> handleDataIntegrity(
            DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn(
                "Violação de integridade (traceId={}, path={}): {}",
                ProblemDetailFactory.currentTraceId(),
                request.getRequestURI(),
                ex.getMostSpecificCause().getClass().getSimpleName());
        return respond(
                ErrorCode.CONFLICT,
                "Os dados informados conflitam com registros existentes.",
                request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDetail> handleUnreadableBody(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        return respond(
                ErrorCode.INVALID_REQUEST_BODY,
                "Corpo da requisição inválido ou malformado.",
                request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ProblemDetail> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        return respond(
                ErrorCode.METHOD_NOT_ALLOWED,
                "Método HTTP não suportado para este recurso.",
                request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ProblemDetail> handleNoResourceFound(
            NoResourceFoundException ex, HttpServletRequest request) {
        return respond(ErrorCode.RESOURCE_NOT_FOUND, "O recurso solicitado não existe.", request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error(
                "Erro interno não tratado (traceId={}, path={})",
                ProblemDetailFactory.currentTraceId(),
                request.getRequestURI(),
                ex);
        return respond(
                ErrorCode.INTERNAL_ERROR,
                "Erro interno inesperado. Tente novamente mais tarde.",
                request);
    }

    private ResponseEntity<ProblemDetail> validationResponse(
            List<FieldViolation> errors, HttpServletRequest request) {
        ProblemDetail problem =
                ProblemDetailFactory.create(
                        ErrorCode.VALIDATION_ERROR, INVALID_FIELDS_DETAIL, request);
        problem.setProperty("errors", errors);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
    }

    private ResponseEntity<ProblemDetail> respond(
            ErrorCode code, String detail, HttpServletRequest request) {
        return ResponseEntity.status(code.status())
                .body(ProblemDetailFactory.create(code, detail, request));
    }

    private static String lastPathNode(ConstraintViolation<?> violation) {
        String name = "";
        for (Path.Node node : violation.getPropertyPath()) {
            name = node.getName();
        }
        return name.isEmpty() ? "requisição" : name;
    }
}
