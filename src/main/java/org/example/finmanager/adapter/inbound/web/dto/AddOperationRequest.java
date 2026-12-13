package org.example.finmanager.adapter.inbound.web.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.example.finmanager.application.dto.model.OperationType;

/**
 * Запрос на добавление дохода или расхода.
 *
 * @param type тип операции
 * @param category название категории того же типа
 * @param amount сумма
 * @param date дата или {@code null}, тогда сегодня
 * @param comment комментарий или {@code null}
 */
public record AddOperationRequest(
    @NotNull OperationType type,
    String category,
    BigDecimal amount,
    LocalDate date,
    String comment) {}
