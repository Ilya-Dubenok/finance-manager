package org.example.finmanager.application.dto.result;

/**
 * Оповещение о состоянии кошелька. Тексты строит веб-адаптер по типу оповещения.
 *
 * <p>Два правила (D-07): превышен лимит бюджета категории (A-1) и расходы больше доходов (A-2).
 */
public sealed interface AlertDto permits BudgetExceededAlert, ExpensesExceedIncomeAlert {}
