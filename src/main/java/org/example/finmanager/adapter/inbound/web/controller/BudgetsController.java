package org.example.finmanager.adapter.inbound.web.controller;

import lombok.RequiredArgsConstructor;
import org.example.finmanager.adapter.inbound.web.ApiPaths;
import org.example.finmanager.adapter.inbound.web.dto.BudgetResultResponse;
import org.example.finmanager.adapter.inbound.web.dto.SetBudgetRequest;
import org.example.finmanager.adapter.inbound.web.mapper.WebMapper;
import org.example.finmanager.adapter.inbound.web.security.CurrentLogin;
import org.example.finmanager.application.dto.command.RemoveBudgetCommand;
import org.example.finmanager.application.dto.command.SetBudgetCommand;
import org.example.finmanager.application.dto.result.BudgetResultDto;
import org.example.finmanager.application.port.inbound.BudgetPort;
import org.example.finmanager.application.port.inbound.WalletPort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Бюджеты на расходные категории. */
@RestController
@RequestMapping(ApiPaths.BUDGETS)
@RequiredArgsConstructor
public class BudgetsController {

  private final BudgetPort budgets;
  private final WalletPort wallets;
  private final WebMapper mapper;

  /** Устанавливает бюджет категории или заменяет существующий. */
  @PutMapping
  public BudgetResultResponse set(
      @CurrentLogin String login, @RequestBody SetBudgetRequest request) {
    SetBudgetCommand command = mapper.toCommand(login, request);
    BudgetResultDto result = budgets.setBudget(command);
    wallets.saveChanges();
    return mapper.toResponse(result);
  }

  /** Удаляет бюджет категории. */
  @DeleteMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void remove(@CurrentLogin String login, @RequestParam String category) {
    RemoveBudgetCommand command = mapper.toRemoveCommand(login, category);
    budgets.removeBudget(command);
    wallets.saveChanges();
  }
}
