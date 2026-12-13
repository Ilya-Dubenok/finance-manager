package org.example.finmanager.adapter.inbound.web.dto;

import java.math.BigDecimal;

/**
 * Запрос на перевод; отправитель — вошедший пользователь.
 *
 * @param toLogin логин получателя
 * @param amount сумма
 * @param comment комментарий или {@code null}
 */
public record TransferRequest(String toLogin, BigDecimal amount, String comment) {}
