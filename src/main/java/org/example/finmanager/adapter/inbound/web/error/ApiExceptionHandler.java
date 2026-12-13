package org.example.finmanager.adapter.inbound.web.error;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.finmanager.adapter.inbound.web.message.MessageCatalog;
import org.example.finmanager.adapter.inbound.web.message.MessageKeys;
import org.example.finmanager.application.exception.ApplicationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Превращает отказы сервисов и непредвиденные ошибки в ответы {@code application/problem+json}.
 * Ошибки самого запроса (нечитаемое тело, неверный параметр) разбирает {@link
 * ResponseEntityExceptionHandler}.
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

  /** Свойство ответа с номером сообщения из каталога, например {@code B-105}. */
  public static final String ERROR_ID_PROPERTY = "errorId";

  private static final String WWW_AUTHENTICATE_VALUE = "Basic realm=\"finance-manager\"";

  private final MessageCatalog messages;

  /** Отказ сервиса: статус по коду, текст из каталога сообщений. */
  @ExceptionHandler(ApplicationException.class)
  public ResponseEntity<ProblemDetail> handleApplication(ApplicationException exception) {
    HttpStatus status = ErrorStatusResolver.statusOf(exception.getCode());
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, messages.describe(exception));
    problem.setTitle(exception.getCode().name());
    problem.setProperty(ERROR_ID_PROPERTY, exception.getCode().getCatalogId());
    if (status.is5xxServerError()) {
      log.error("The request failed: {}", exception.getCode(), exception);
    }
    ResponseEntity.BodyBuilder response = ResponseEntity.status(status);
    if (status == HttpStatus.UNAUTHORIZED) {
      response.header(HttpHeaders.WWW_AUTHENTICATE, WWW_AUTHENTICATE_VALUE);
    }
    return response.body(problem);
  }

  /** Всё остальное: подробности только в журнале, клиенту общее сообщение. */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ProblemDetail> handleUnexpected(Exception exception) {
    log.error("Unexpected error while handling the request", exception);
    HttpStatus status = HttpStatus.INTERNAL_SERVER_ERROR;
    String detail = messages.get(MessageKeys.ERROR_INTERNAL);
    return ResponseEntity.status(status).body(ProblemDetail.forStatusAndDetail(status, detail));
  }
}
