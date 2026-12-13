package org.example.finmanager.adapter.inbound.web.mapper;

import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.example.finmanager.adapter.inbound.web.dto.AlertResponse;
import org.example.finmanager.adapter.inbound.web.message.MessageCatalog;
import org.example.finmanager.adapter.inbound.web.message.MessageKeys;
import org.example.finmanager.application.dto.result.AlertDto;
import org.example.finmanager.application.dto.result.BudgetExceededAlert;
import org.example.finmanager.application.dto.result.ExpensesExceedIncomeAlert;
import org.springframework.stereotype.Component;

/** Превращает оповещение сервиса в ответ с готовым текстом. */
@Component
@RequiredArgsConstructor
public class AlertResponseMapper {

  /** Вид оповещения A-1. */
  public static final String TYPE_BUDGET_EXCEEDED = "BUDGET_EXCEEDED";

  /** Вид оповещения A-2. */
  public static final String TYPE_EXPENSES_EXCEED_INCOME = "EXPENSES_EXCEED_INCOME";

  private final MessageCatalog messages;

  /**
   * Строит ответ по оповещению.
   *
   * @param alert оповещение сервиса
   * @return вид, текст и значения, на которых оно основано
   */
  public AlertResponse toResponse(AlertDto alert) {
    return switch (alert) {
      case BudgetExceededAlert exceeded -> budgetExceeded(exceeded);
      case ExpensesExceedIncomeAlert imbalance -> expensesExceedIncome(imbalance);
    };
  }

  private AlertResponse budgetExceeded(BudgetExceededAlert alert) {
    BigDecimal over = alert.spent().subtract(alert.limit());
    String message =
        messages.get(
            MessageKeys.ALERT_BUDGET_EXCEEDED,
            alert.category(),
            alert.spent(),
            alert.limit(),
            over);
    return new AlertResponse(
        TYPE_BUDGET_EXCEEDED,
        message,
        alert.category(),
        alert.limit(),
        alert.spent(),
        null,
        null);
  }

  private AlertResponse expensesExceedIncome(ExpensesExceedIncomeAlert alert) {
    String message =
        messages.get(MessageKeys.ALERT_EXPENSES_EXCEED_INCOME, alert.expense(), alert.income());
    return new AlertResponse(
        TYPE_EXPENSES_EXCEED_INCOME, message, null, null, null, alert.income(), alert.expense());
  }
}
