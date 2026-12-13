package org.example.finmanager.adapter.inbound.web.dto;

import java.math.BigDecimal;

/**
 * Вошедший пользователь.
 *
 * @param login логин
 * @param balance баланс: доходы минус расходы за всё время
 */
public record MeResponse(String login, BigDecimal balance) {}
