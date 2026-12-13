package org.example.finmanager.adapter.inbound.web.error;

import lombok.experimental.UtilityClass;
import org.example.finmanager.application.exception.ErrorCode;
import org.springframework.http.HttpStatus;

/** Выбирает статус HTTP по причине отказа; новый {@link ErrorCode} без статуса не соберётся. */
@UtilityClass
public class ErrorStatusResolver {

  /**
   * Возвращает статус ответа.
   *
   * @param code причина отказа
   * @return статус HTTP
   */
  public HttpStatus statusOf(ErrorCode code) {
    return switch (code) {
      case INVALID_CREDENTIALS -> HttpStatus.UNAUTHORIZED;
      case USER_NOT_FOUND, CATEGORY_NOT_FOUND, BUDGET_NOT_FOUND -> HttpStatus.NOT_FOUND;
      case CATEGORY_ALREADY_EXISTS, CATEGORY_HAS_OPERATIONS -> HttpStatus.CONFLICT;
      case INSUFFICIENT_FUNDS -> HttpStatus.UNPROCESSABLE_CONTENT;
      case EMPTY_VALUE,
          AMOUNT_NOT_POSITIVE,
          AMOUNT_TOO_MANY_DECIMALS,
          AMOUNT_TOO_LARGE,
          DATE_IN_FUTURE,
          PERIOD_INVALID,
          VALUE_TOO_LONG,
          NAME_INVALID_CHARS,
          COMMENT_INVALID_CHARS,
          SELF_TRANSFER,
          SYSTEM_CATEGORY,
          BUDGET_FOR_INCOME_CATEGORY,
          BUDGET_LIMIT_NOT_POSITIVE,
          RESERVED_NAME,
          IMPORT_INVALID -> HttpStatus.BAD_REQUEST;
      case WALLET_CORRUPTED,
          SAVE_FAILED,
          USERS_FILE_IO,
          USERS_FILE_NO_SEPARATOR,
          USERS_FILE_BAD_LOGIN,
          USERS_FILE_EMPTY_PASSWORD,
          USERS_FILE_DUPLICATE_LOGIN,
          USERS_FILE_NO_USERS -> HttpStatus.INTERNAL_SERVER_ERROR;
    };
  }
}
