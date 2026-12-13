package org.example.finmanager.config;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.finmanager.application.exception.ApplicationException;
import org.example.finmanager.application.port.inbound.WalletPort;
import org.springframework.stereotype.Component;

/**
 * Записывает изменённые кошельки при остановке сервера (Ctrl+C, SIGTERM). Обычно всё уже записано
 * после каждого изменяющего запроса; это страховка на случай, когда запись тогда не удалась.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WalletShutdownSaver {

  private final WalletPort wallets;

  /** Сохраняет данные; ошибка пишется в журнал, остановке она не мешает. */
  @PreDestroy
  public void saveOnShutdown() {
    try {
      wallets.saveChanges();
    } catch (ApplicationException e) {
      log.error("Cannot save the data on shutdown", e);
    }
  }
}
