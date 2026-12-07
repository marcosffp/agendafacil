package com.agendafacil.support;

import java.time.LocalDateTime;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.agendafacil.error.TimeConflictException;

/**
 * Controller existente só nos testes, para exercitar o tratador global de erros
 * antes de as rotas reais existirem (M2 e M3).
 */
@RestController
@RequestMapping("/test-probe")
public class ErrorProbeController {

    public record Corpo(@NotBlank(message = "é obrigatório") String clientName,
                        @NotNull(message = "é obrigatório") LocalDateTime startAt) {
    }

    @PostMapping("/body")
    public String body(@Valid @RequestBody Corpo corpo) {
        return "ok";
    }

    @GetMapping("/param")
    public String param(@RequestParam LocalDateTime when) {
        return "ok";
    }

    @GetMapping("/path/{id}")
    public String path(@PathVariable Long id) {
        return "ok";
    }

    @GetMapping("/conflict")
    public String conflict() {
        throw new TimeConflictException();
    }

    @GetMapping("/db-down")
    public String dbDown() {
        throw new DataAccessResourceFailureException("conexão perdida (simulada)");
    }

    @GetMapping("/db-timeout")
    public String dbTimeout() {
        throw new QueryTimeoutException("timeout (simulado)");
    }

    @GetMapping("/db-no-transaction")
    public String dbNoTransaction() {
        throw new CannotCreateTransactionException("não foi possível abrir a conexão (simulado)");
    }

    @GetMapping("/bug")
    public String bug() {
        throw new IllegalStateException("defeito inesperado (simulado)");
    }
}
