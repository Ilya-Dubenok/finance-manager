package org.example.finmanager.adapter.inbound.web.dto;

import java.util.List;
import org.example.finmanager.application.dto.model.OperationDto;

/**
 * Результат добавления операции.
 *
 * @param operation добавленная операция
 * @param alerts оповещения по состоянию кошелька после операции
 */
public record OperationResultResponse(OperationDto operation, List<AlertResponse> alerts) {}
