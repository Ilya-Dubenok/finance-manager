package org.example.finmanager.adapter.inbound.web.dto;

import java.util.List;

/**
 * Результат импорта снимка.
 *
 * @param categoryCount число категорий в снимке
 * @param budgetCount число бюджетов в снимке
 * @param operationCount число операций в снимке
 * @param originalOwner владелец, указанный в снимке, или {@code null}
 * @param ownerMismatch {@code true}, если владелец снимка не совпадает с текущим пользователем
 * @param alerts оповещения по состоянию кошелька после импорта
 */
public record ImportResponse(
    int categoryCount,
    int budgetCount,
    int operationCount,
    String originalOwner,
    boolean ownerMismatch,
    List<AlertResponse> alerts) {}
