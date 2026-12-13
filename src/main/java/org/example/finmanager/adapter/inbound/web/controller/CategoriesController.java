package org.example.finmanager.adapter.inbound.web.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.finmanager.adapter.inbound.web.ApiPaths;
import org.example.finmanager.adapter.inbound.web.dto.CreateCategoryRequest;
import org.example.finmanager.adapter.inbound.web.dto.RenameCategoryRequest;
import org.example.finmanager.adapter.inbound.web.mapper.WebMapper;
import org.example.finmanager.adapter.inbound.web.security.CurrentLogin;
import org.example.finmanager.application.dto.command.CreateCategoryCommand;
import org.example.finmanager.application.dto.command.DeleteCategoryCommand;
import org.example.finmanager.application.dto.command.RenameCategoryCommand;
import org.example.finmanager.application.dto.model.CategoryDto;
import org.example.finmanager.application.dto.model.OperationType;
import org.example.finmanager.application.dto.result.CategoryViewDto;
import org.example.finmanager.application.port.inbound.CategoryPort;
import org.example.finmanager.application.port.inbound.WalletPort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Категории. Тип и название существующей категории передаются в параметрах запроса, а не в пути:
 * в названии может быть {@code /}.
 */
@RestController
@RequestMapping(ApiPaths.CATEGORIES)
@RequiredArgsConstructor
public class CategoriesController {

  private final CategoryPort categories;
  private final WalletPort wallets;
  private final WebMapper mapper;

  /** Возвращает все категории по алфавиту. */
  @GetMapping
  public List<CategoryViewDto> list(@CurrentLogin String login) {
    return categories.listCategories(login);
  }

  /** Создаёт категорию. */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public CategoryDto create(
      @CurrentLogin String login, @Valid @RequestBody CreateCategoryRequest request) {
    CreateCategoryCommand command = mapper.toCommand(login, request);
    CategoryDto created = categories.createCategory(command);
    wallets.saveChanges();
    return created;
  }

  /** Переименовывает категорию. */
  @PatchMapping
  public CategoryDto rename(
      @CurrentLogin String login,
      @RequestParam OperationType type,
      @RequestParam String name,
      @RequestBody RenameCategoryRequest request) {
    RenameCategoryCommand command = mapper.toCommand(login, type, name, request);
    CategoryDto renamed = categories.renameCategory(command);
    wallets.saveChanges();
    return renamed;
  }

  /** Удаляет категорию без операций. */
  @DeleteMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(
      @CurrentLogin String login, @RequestParam OperationType type, @RequestParam String name) {
    DeleteCategoryCommand command = mapper.toDeleteCommand(login, type, name);
    categories.deleteCategory(command);
    wallets.saveChanges();
  }
}
