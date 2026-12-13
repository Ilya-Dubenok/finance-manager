package org.example.finmanager.adapter.inbound.web.dto;

import java.math.BigDecimal;
import java.util.List;
import org.example.finmanager.application.dto.command.PeriodDto;
import org.example.finmanager.application.dto.result.BudgetStatusDto;
import org.example.finmanager.application.dto.result.CategoryAmountDto;

/**
 * Сводка по кошельку.
 *
 * @param period период, за который считаются доходы и расходы
 * @param hasOperations есть ли в периоде хотя бы одна операция
 * @param totalIncome доходы за период
 * @param totalExpense расходы за период
 * @param balance баланс за всё время
 * @param incomeByCategory доходы по категориям за период
 * @param expenseByCategory расходы по категориям за период
 * @param budgets состояние всех бюджетов за всё время
 * @param alerts оповещения по бюджетам и по соотношению доходов и расходов
 */
public record SummaryResponse(
    PeriodDto period,
    boolean hasOperations,
    BigDecimal totalIncome,
    BigDecimal totalExpense,
    BigDecimal balance,
    List<CategoryAmountDto> incomeByCategory,
    List<CategoryAmountDto> expenseByCategory,
    List<BudgetStatusDto> budgets,
    List<AlertResponse> alerts) {}
