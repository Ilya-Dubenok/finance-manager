package org.example.finmanager.adapter.inbound.web.dto;

import java.math.BigDecimal;

/**
 * Запрос на установку бюджета.
 *
 * @param category название расходной категории
 * @param limit новый лимит
 */
public record SetBudgetRequest(String category, BigDecimal limit) {}
