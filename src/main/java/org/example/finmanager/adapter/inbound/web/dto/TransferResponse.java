package org.example.finmanager.adapter.inbound.web.dto;

import java.util.List;
import org.example.finmanager.application.dto.model.OperationDto;

/**
 * Результат перевода.
 *
 * @param operation расход, добавленный отправителю
 * @param toLogin логин получателя
 * @param alerts оповещения отправителю по состоянию его кошелька
 */
public record TransferResponse(
    OperationDto operation, String toLogin, List<AlertResponse> alerts) {}
