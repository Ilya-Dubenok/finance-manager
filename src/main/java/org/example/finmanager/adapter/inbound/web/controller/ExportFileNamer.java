package org.example.finmanager.adapter.inbound.web.controller;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Даёт имя файла экспорта: {@code <логин>-<yyyyMMdd-HHmmss><расширение>}. */
@Component
@RequiredArgsConstructor
public class ExportFileNamer {

  private static final String NAME_SEPARATOR = "-";
  private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

  private final Clock clock;

  /**
   * Строит имя файла.
   *
   * @param login логин владельца
   * @param extension расширение с точкой
   * @return имя файла
   */
  public String nameFor(String login, String extension) {
    String stamp = STAMP.format(LocalDateTime.now(clock));
    return login + NAME_SEPARATOR + stamp + extension;
  }
}
