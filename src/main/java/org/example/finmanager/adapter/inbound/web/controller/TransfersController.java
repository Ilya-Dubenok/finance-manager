package org.example.finmanager.adapter.inbound.web.controller;

import lombok.RequiredArgsConstructor;
import org.example.finmanager.adapter.inbound.web.ApiPaths;
import org.example.finmanager.adapter.inbound.web.dto.TransferRequest;
import org.example.finmanager.adapter.inbound.web.dto.TransferResponse;
import org.example.finmanager.adapter.inbound.web.mapper.WebMapper;
import org.example.finmanager.adapter.inbound.web.security.CurrentLogin;
import org.example.finmanager.application.dto.command.TransferCommand;
import org.example.finmanager.application.dto.result.TransferResultDto;
import org.example.finmanager.application.port.inbound.TransferPort;
import org.example.finmanager.application.port.inbound.WalletPort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Переводы другому пользователю. */
@RestController
@RequestMapping(ApiPaths.TRANSFERS)
@RequiredArgsConstructor
public class TransfersController {

  private final TransferPort transfers;
  private final WalletPort wallets;
  private final WebMapper mapper;

  /** Переводит деньги; отправитель — вошедший пользователь. */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public TransferResponse transfer(
      @CurrentLogin String login, @RequestBody TransferRequest request) {
    TransferCommand command = mapper.toCommand(login, request);
    TransferResultDto result = transfers.transfer(command);
    wallets.saveChanges();
    return mapper.toResponse(result);
  }
}
