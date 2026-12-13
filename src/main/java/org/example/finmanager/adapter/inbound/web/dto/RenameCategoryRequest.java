package org.example.finmanager.adapter.inbound.web.dto;

/**
 * Запрос на переименование категории; тип и текущее название приходят в параметрах запроса.
 *
 * @param newName новое название
 */
public record RenameCategoryRequest(String newName) {}
