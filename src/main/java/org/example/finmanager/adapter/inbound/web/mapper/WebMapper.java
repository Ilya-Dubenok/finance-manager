package org.example.finmanager.adapter.inbound.web.mapper;

import java.time.LocalDate;
import org.example.finmanager.adapter.inbound.web.dto.AddOperationRequest;
import org.example.finmanager.adapter.inbound.web.dto.BudgetResultResponse;
import org.example.finmanager.adapter.inbound.web.dto.CreateCategoryRequest;
import org.example.finmanager.adapter.inbound.web.dto.ImportResponse;
import org.example.finmanager.adapter.inbound.web.dto.OperationResultResponse;
import org.example.finmanager.adapter.inbound.web.dto.RenameCategoryRequest;
import org.example.finmanager.adapter.inbound.web.dto.SetBudgetRequest;
import org.example.finmanager.adapter.inbound.web.dto.SummaryResponse;
import org.example.finmanager.adapter.inbound.web.dto.TransferRequest;
import org.example.finmanager.adapter.inbound.web.dto.TransferResponse;
import org.example.finmanager.application.dto.command.AddOperationCommand;
import org.example.finmanager.application.dto.command.CreateCategoryCommand;
import org.example.finmanager.application.dto.command.DeleteCategoryCommand;
import org.example.finmanager.application.dto.command.PeriodDto;
import org.example.finmanager.application.dto.command.RemoveBudgetCommand;
import org.example.finmanager.application.dto.command.RenameCategoryCommand;
import org.example.finmanager.application.dto.command.SetBudgetCommand;
import org.example.finmanager.application.dto.command.TransferCommand;
import org.example.finmanager.application.dto.model.OperationType;
import org.example.finmanager.application.dto.result.BudgetResultDto;
import org.example.finmanager.application.dto.result.ImportResultDto;
import org.example.finmanager.application.dto.result.OperationResultDto;
import org.example.finmanager.application.dto.result.SummaryDto;
import org.example.finmanager.application.dto.result.TransferResultDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Превращает запросы HTTP в команды application, а результаты сервисов — в ответы. */
@Mapper(componentModel = "spring", uses = AlertResponseMapper.class)
public interface WebMapper {

  /** Собирает команду добавления операции. */
  AddOperationCommand toCommand(String login, AddOperationRequest request);

  /** Собирает команду создания категории. */
  CreateCategoryCommand toCommand(String login, CreateCategoryRequest request);

  /** Собирает команду переименования категории. */
  RenameCategoryCommand toCommand(
      String login, OperationType type, String name, RenameCategoryRequest request);

  /** Собирает команду установки бюджета. */
  SetBudgetCommand toCommand(String login, SetBudgetRequest request);

  /** Собирает команду перевода; отправитель — вошедший пользователь. */
  TransferCommand toCommand(String fromLogin, TransferRequest request);

  /** Собирает команду удаления категории. */
  DeleteCategoryCommand toDeleteCommand(String login, OperationType type, String name);

  /** Собирает команду удаления бюджета. */
  RemoveBudgetCommand toRemoveCommand(String login, String category);

  /** Собирает период из необязательных границ. */
  PeriodDto toPeriod(LocalDate from, LocalDate to);

  /** Превращает результат добавления операции в ответ. */
  OperationResultResponse toResponse(OperationResultDto result);

  /** Превращает результат установки бюджета в ответ. */
  BudgetResultResponse toResponse(BudgetResultDto result);

  /** Превращает сводку в ответ. */
  SummaryResponse toResponse(SummaryDto summary);

  /** Превращает результат перевода в ответ. */
  @Mapping(target = "operation", source = "fromOperation")
  TransferResponse toResponse(TransferResultDto result);

  /** Превращает результат импорта в ответ. */
  ImportResponse toResponse(ImportResultDto result);
}
