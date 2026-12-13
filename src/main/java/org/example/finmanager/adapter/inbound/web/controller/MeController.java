package org.example.finmanager.adapter.inbound.web.controller;

import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.example.finmanager.adapter.inbound.web.ApiPaths;
import org.example.finmanager.adapter.inbound.web.dto.MeResponse;
import org.example.finmanager.adapter.inbound.web.security.CurrentLogin;
import org.example.finmanager.application.port.inbound.StatisticsPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Вошедший пользователь; удобно, чтобы проверить логин и пароль. */
@RestController
@RequestMapping(ApiPaths.ME)
@RequiredArgsConstructor
public class MeController {

  private final StatisticsPort statistics;

  /** Возвращает логин и баланс. */
  @GetMapping
  public MeResponse me(@CurrentLogin String login) {
    BigDecimal balance = statistics.balance(login);
    return new MeResponse(login, balance);
  }
}
