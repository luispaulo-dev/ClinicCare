package br.com.cliniccare.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.ConstraintViolationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.Map;
import java.util.NoSuchElementException;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler({org.springframework.orm.ObjectOptimisticLockingFailureException.class,
            jakarta.persistence.OptimisticLockException.class})
    ResponseEntity<?> conflict(Exception ex) {
        Map<String,Object> body = new LinkedHashMap<>();
        body.put("erro", "Registro alterado simultaneamente. Recarregue e tente novamente.");
        body.put("correlationId", UUID.randomUUID().toString());
        return ResponseEntity.status(409).body(body);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<?> badRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(body(safe(ex.getMessage(), "Dados inválidos.")));
    }

    @ExceptionHandler(NoSuchElementException.class)
    ResponseEntity<?> notFound(NoSuchElementException ex) {
        return ResponseEntity.status(404).body(body(safe(ex.getMessage(), "Registro não encontrado.")));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<?> forbidden(AccessDeniedException ex) {
        return ResponseEntity.status(403).body(body(safe(ex.getMessage(), "Você não possui permissão para esta operação.")));
    }

    /** Preserva os status HTTP intencionais lançados pelos serviços (401, 403, 404 etc.). */
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<?> responseStatus(ResponseStatusException ex) {
        String fallback = ex.getStatusCode().is4xxClientError()
            ? "Não foi possível concluir a solicitação. Verifique os dados e suas permissões."
            : "Não foi possível concluir a solicitação.";
        return ResponseEntity.status(ex.getStatusCode())
            .body(body(ex.getStatusCode().is5xxServerError() ? fallback : safe(ex.getReason(), fallback)));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<?> validation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream().findFirst()
            .map(error -> {
                String field = switch (error.getField()) {
                    case "fullName" -> "Nome completo";
                    case "socialName" -> "Nome social";
                    case "email" -> "E-mail";
                    case "phone" -> "Telefone";
                    case "documentNumber" -> "Documento";
                    case "guardianName" -> "Nome do responsável";
                    case "guardianDocument" -> "Documento do responsável";
                    default -> error.getField();
                };
                return switch (String.valueOf(error.getCode())) {
                    case "NotBlank", "NotNull" -> field + " é obrigatório.";
                    case "Size" -> field + " ultrapassou o limite de caracteres permitido.";
                    case "Email" -> "Informe um endereço de e-mail válido.";
                    default -> field + ": " + error.getDefaultMessage();
                };
            }).orElse("Revise os campos obrigatórios do formulário.");
        return ResponseEntity.badRequest().body(body(message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<?> unreadable(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(body("Um dos campos está em formato inválido. Revise datas, números e o conteúdo enviado."));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class,
        ConstraintViolationException.class})
    ResponseEntity<?> badParameter(Exception ex) {
        return ResponseEntity.badRequest().body(body("Um parâmetro da solicitação está ausente ou em formato inválido."));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<?> noResource(NoResourceFoundException ex) {
        return ResponseEntity.status(404).body(body("Recurso não encontrado."));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<?> methodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return ResponseEntity.status(405).body(body("Método não permitido para este recurso."));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<?> uploadTooLarge(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(413).body(body("O arquivo enviado excede o tamanho máximo permitido."));
    }

    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<?> illegalState(IllegalStateException ex) {
        // Não vazar detalhes internos (configuração, SQL, caminhos) para o cliente.
        log.error("Estado inválido ao processar a requisição", ex);
        return ResponseEntity.internalServerError()
            .body(body("Erro interno ao processar a operação. Tente novamente ou contate o suporte."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<?> conflict(DataIntegrityViolationException ex) {
        Throwable root = rootCause(ex);
        String details = root.getMessage() == null ? "" : root.getMessage().toLowerCase();
        String message;
        String state = root instanceof SQLException sql ? sql.getSQLState() : null;
        if ("22001".equals(state))
            message = "Um dos campos excede o limite de caracteres permitido. Revise nome, e-mail, telefone e documento.";
        else if ("23505".equals(state) || details.contains("duplicate key") || details.contains("unique constraint"))
            message = "Já existe um cadastro com um dado que precisa ser exclusivo. Confira e-mail e documento.";
        else if (details.contains("not-null") || details.contains("not null"))
            message = "Um campo obrigatório não foi informado. Revise os dados do formulário.";
        else if (details.contains("foreign key") || details.contains("foreign_key"))
            message = "Um registro relacionado não existe mais ou não pertence a esta clínica. Atualize a tela e tente novamente.";
        else if (details.contains("check constraint") || details.contains("check_constraint"))
            message = "Um dos valores informados não atende às regras do cadastro.";
        else message = "O banco de dados recusou os dados enviados. Revise os campos e tente novamente.";
        log.warn("Violação de integridade ao processar a requisição", ex);
        return ResponseEntity.status(409).body(body(message));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<?> unexpected(Exception ex) {
        log.error("Erro não tratado ao processar a requisição", ex);
        String message = null;
        Throwable root = rootCause(ex);
        if (message == null && root instanceof SQLException sql) {
            String state = sql.getSQLState();
            if ("42501".equals(state)) message = "O banco de dados bloqueou a operação por falta de permissão ou contexto da clínica (RLS).";
            else if ("22001".equals(state)) message = "Um dos campos excede o limite de caracteres permitido. Revise os dados do formulário.";
            else if ("23502".equals(state)) message = "Um campo obrigatório não foi informado.";
            else if ("23503".equals(state)) message = "Um registro relacionado não existe ou não pertence a esta clínica.";
            else if ("23505".equals(state)) message = "Já existe um cadastro com um dado que precisa ser exclusivo.";
        }
        if (message == null || message.isBlank()) message = "Erro interno ao processar a operação. Consulte os logs da API para identificar a causa.";
        return ResponseEntity.internalServerError().body(body(message));
    }

    private Map<String, Object> body(String message) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("erro", message);
        result.put("correlationId", UUID.randomUUID().toString());
        return result;
    }

    private Throwable rootCause(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) current = current.getCause();
        return current;
    }

    private String safe(String message, String fallback) {
        return message == null || message.isBlank() ? fallback : message;
    }
}
