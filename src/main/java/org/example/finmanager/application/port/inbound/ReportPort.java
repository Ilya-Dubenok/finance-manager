package org.example.finmanager.application.port.inbound;

import org.example.finmanager.application.dto.result.ImportResultDto;

/** Обмен данными: экспорт снимка и операций, импорт снимка. Данные передаются содержимым файлов. */
public interface ReportPort {

  /**
   * Экспортирует кошелёк в JSON-снимок.
   *
   * @param login логин владельца
   * @return содержимое JSON-файла в UTF-8
   */
  byte[] exportSnapshot(String login);

  /**
   * Экспортирует операции в CSV.
   *
   * @param login логин владельца
   * @return содержимое CSV-файла в UTF-8 с BOM
   */
  byte[] exportOperationsCsv(String login);

  /**
   * Импортирует снимок: кошелёк пользователя целиком заменяется содержимым снимка. Импорт идёт
   * целиком или никак.
   *
   * @param login логин владельца
   * @param content содержимое JSON-файла снимка
   * @return сколько записей импортировано, владелец снимка и оповещения
   * @throws org.example.finmanager.application.exception.ApplicationException {@code
   *     IMPORT_INVALID}, если содержимое не соответствует формату или не проходит проверку
   */
  ImportResultDto importSnapshot(String login, byte[] content);
}
