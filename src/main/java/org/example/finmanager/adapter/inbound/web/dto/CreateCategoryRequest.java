package org.example.finmanager.adapter.inbound.web.dto;

import jakarta.validation.constraints.NotNull;
import org.example.finmanager.application.dto.model.OperationType;

/**
 * Запрос на создание категории.
 *
 * @param type тип категории
 * @param name название
 */
public record CreateCategoryRequest(@NotNull OperationType type, String name) {}
