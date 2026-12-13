package org.example.finmanager.adapter.inbound.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;

/**
 * Оповещение в ответе. Поля, не относящиеся к виду оповещения, не передаются.
 *
 * @param type вид оповещения: {@code BUDGET_EXCEEDED} или {@code EXPENSES_EXCEED_INCOME}
 * @param message готовый текст
 * @param category категория (только у превышения бюджета)
 * @param limit лимит бюджета (только у превышения бюджета)
 * @param spent потрачено по категории (только у превышения бюджета)
 * @param income доходы (только у превышения расходами доходов)
 * @param expense расходы (только у превышения расходами доходов)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AlertResponse(
    String type,
    String message,
    String category,
    BigDecimal limit,
    BigDecimal spent,
    BigDecimal income,
    BigDecimal expense) {}
