package org.example.finmanager.adapter.inbound.web.message;

import lombok.experimental.UtilityClass;

/**
 * Ключи сообщений из {@code messages_en.properties}.
 *
 * <p>Сообщения об отказах сервисов ({@code E-xxx}, {@code B-xxx}, {@code S-xxx}) здесь не
 * перечислены: их ключи приходят из {@code ErrorCode}.
 */
@UtilityClass
public class MessageKeys {

  /** Превышен лимит бюджета категории. */
  public static final String ALERT_BUDGET_EXCEEDED = "alert.budget-exceeded";

  /** Расходы больше доходов. */
  public static final String ALERT_EXPENSES_EXCEED_INCOME = "alert.expenses-exceed-income";

  /** Общее сообщение о внутренней ошибке. */
  public static final String ERROR_INTERNAL = "error.internal";
}
