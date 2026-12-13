package org.example.finmanager.adapter.inbound.web.controller;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.finmanager.adapter.inbound.web.ApiPaths;
import org.example.finmanager.adapter.inbound.web.dto.AddOperationRequest;
import org.example.finmanager.adapter.inbound.web.dto.OperationResultResponse;
import org.example.finmanager.adapter.inbound.web.mapper.WebMapper;
import org.example.finmanager.adapter.inbound.web.security.CurrentLogin;
import org.example.finmanager.application.dto.command.AddOperationCommand;
import org.example.finmanager.application.dto.command.PeriodDto;
import org.example.finmanager.application.dto.model.OperationDto;
import org.example.finmanager.application.dto.result.OperationResultDto;
import org.example.finmanager.application.port.inbound.OperationPort;
import org.example.finmanager.application.port.inbound.WalletPort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Доходы и расходы. */
@RestController
@RequestMapping(ApiPaths.OPERATIONS)
@RequiredArgsConstructor
public class OperationsController {

  private final OperationPort operations;
  private final WalletPort wallets;
  private final WebMapper mapper;

  /** Добавляет доход или расход. */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public OperationResultResponse add(
      @CurrentLogin String login, @Valid @RequestBody AddOperationRequest request) {
    AddOperationCommand command = mapper.toCommand(login, request);
    OperationResultDto result = operations.addOperation(command);
    wallets.saveChanges();
    return mapper.toResponse(result);
  }

  /** Возвращает операции за период; границы необязательны, даты в формате {@code yyyy-MM-dd}. */
  @GetMapping
  public List<OperationDto> list(
      @CurrentLogin String login,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate to) {
    PeriodDto period = mapper.toPeriod(from, to);
    return operations.listOperations(login, period);
  }
}
