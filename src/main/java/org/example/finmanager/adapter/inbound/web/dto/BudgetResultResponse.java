package org.example.finmanager.adapter.inbound.web.dto;

import java.util.List;
import org.example.finmanager.application.dto.result.BudgetStatusDto;

/**
 * Результат установки бюджета.
 *
 * @param status состояние бюджета после установки
 * @param alerts оповещения по бюджету этой категории
 */
public record BudgetResultResponse(BudgetStatusDto status, List<AlertResponse> alerts) {}
