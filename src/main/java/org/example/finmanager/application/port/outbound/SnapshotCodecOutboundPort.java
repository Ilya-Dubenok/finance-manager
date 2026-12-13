package org.example.finmanager.application.port.outbound;

import org.example.finmanager.application.dto.model.WalletDto;

/** Кодирование снимка кошелька в JSON (формат тот же, что у файла кошелька) и обратно. */
public interface SnapshotCodecOutboundPort {

  /**
   * Кодирует кошелёк в снимок.
   *
   * @param wallet кошелёк
   * @return JSON в UTF-8
   * @throws org.example.finmanager.application.exception.StorageIoException если кошелёк не
   *     удалось закодировать
   */
  byte[] encode(WalletDto wallet);

  /**
   * Разбирает снимок. Владелец в результате — тот, что указан в снимке, он может быть {@code null}.
   *
   * @param content содержимое снимка
   * @return содержимое снимка без проверки бизнес-правил
   * @throws org.example.finmanager.application.exception.StorageFormatException если содержимое
   *     не соответствует формату
   */
  WalletDto decode(byte[] content);
}
