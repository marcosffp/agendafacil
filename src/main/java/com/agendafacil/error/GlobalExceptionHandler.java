package com.agendafacil.error;

import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Tratador global: toda resposta de erro sai no formato {code, message}, sem stack trace.
 *
 * <p>O Spring escolhe o @ExceptionHandler cuja exceção é a mais próxima na hierarquia,
 * então os tratadores específicos têm prioridade sobre o genérico de {@link Exception} (500).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ---- Exceções do sistema (regras de negócio) ----

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApi(ApiException ex) {
        return responder(ex.getCode(), ex.getMessage());
    }

    // ---- Entrada inválida -> 400 VALIDATION_ERROR ----

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleBeanValidation(MethodArgumentNotValidException ex) {
        String detalhes = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::descrever)
                .sorted()
                .collect(Collectors.joining("; "));
        return responder(ErrorCode.VALIDATION_ERROR, detalhes.isEmpty() ? "Corpo da requisição inválido" : detalhes);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException ex) {
        return responder(ErrorCode.VALIDATION_ERROR,
                "Corpo da requisição ilegível: JSON malformado ou campo com formato inválido "
                        + "(datas no formato yyyy-MM-dd'T'HH:mm)");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParam(MissingServletRequestParameterException ex) {
        return responder(ErrorCode.VALIDATION_ERROR, "Parâmetro obrigatório ausente: " + ex.getParameterName());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return responder(ErrorCode.VALIDATION_ERROR,
                "Valor inválido para '" + ex.getName() + "': " + ex.getValue());
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleMethodValidation(HandlerMethodValidationException ex) {
        String detalhes = ex.getAllErrors().stream()
                .map(e -> e.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return responder(ErrorCode.VALIDATION_ERROR, detalhes.isEmpty() ? "Parâmetros inválidos" : detalhes);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
        String detalhes = ex.getConstraintViolations().stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return responder(ErrorCode.VALIDATION_ERROR, detalhes);
    }

    // ---- Roteamento ----

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex) {
        return responder(ErrorCode.ROUTE_NOT_FOUND, "Rota não encontrada: /" + ex.getResourcePath());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return responder(ErrorCode.METHOD_NOT_ALLOWED, "Método " + ex.getMethod() + " não suportado nesta rota");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMediaType(HttpMediaTypeNotSupportedException ex) {
        return responder(ErrorCode.UNSUPPORTED_MEDIA_TYPE, ErrorCode.UNSUPPORTED_MEDIA_TYPE.mensagemPadrao());
    }

    // ---- Dependência (banco) falhou -> 503, a operação pode ser repetida ----

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorResponse> handleDataAccess(DataAccessException ex) {
        log.warn("Falha de acesso ao banco ({}): {}", ex.getClass().getSimpleName(), ex.getMessage());
        return responder(ErrorCode.SERVICE_UNAVAILABLE, ErrorCode.SERVICE_UNAVAILABLE.mensagemPadrao());
    }

    /**
     * Banco fora do ar antes de a transação começar: o Spring não consegue obter a conexão e lança
     * CannotCreateTransactionException, que não é uma DataAccessException. Também é falha de dependência.
     */
    @ExceptionHandler(CannotCreateTransactionException.class)
    public ResponseEntity<ErrorResponse> handleSemTransacao(CannotCreateTransactionException ex) {
        log.warn("Falha ao abrir transação ({}): {}", ex.getClass().getSimpleName(), ex.getMessage());
        return responder(ErrorCode.SERVICE_UNAVAILABLE, ErrorCode.SERVICE_UNAVAILABLE.mensagemPadrao());
    }

    // ---- Qualquer outra coisa -> 500, defeito inesperado ----

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
        log.error("Erro inesperado", ex);
        return responder(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.mensagemPadrao());
    }

    private static ResponseEntity<ErrorResponse> responder(ErrorCode code, String message) {
        return ResponseEntity.status(code.status()).body(ErrorResponse.of(code, message));
    }

    private static String descrever(FieldError erro) {
        return erro.getField() + ": " + erro.getDefaultMessage();
    }
}
