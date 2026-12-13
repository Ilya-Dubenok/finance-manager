package org.example.finmanager.adapter.inbound.web.controller;

import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.example.finmanager.adapter.inbound.web.ApiPaths;
import org.example.finmanager.adapter.inbound.web.dto.ImportResponse;
import org.example.finmanager.adapter.inbound.web.mapper.WebMapper;
import org.example.finmanager.adapter.inbound.web.security.CurrentLogin;
import org.example.finmanager.application.dto.result.ImportResultDto;
import org.example.finmanager.application.port.inbound.ReportPort;
import org.example.finmanager.application.port.inbound.WalletPort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Экспорт снимка и операций файлами, импорт снимка из тела запроса. */
@RestController
@RequestMapping
@RequiredArgsConstructor
public class ReportsController {

  private static final String JSON_EXTENSION = ".json";
  private static final String CSV_EXTENSION = ".csv";
  private static final MediaType CSV_MEDIA_TYPE =
      new MediaType("text", "csv", StandardCharsets.UTF_8);

  private final ReportPort reports;
  private final WalletPort wallets;
  private final WebMapper mapper;
  private final ExportFileNamer fileNamer;

  /** Отдаёт кошелёк JSON-снимком как файл для скачивания. */
  @GetMapping(ApiPaths.EXPORT + ApiPaths.SNAPSHOT)
  public ResponseEntity<byte[]> exportSnapshot(@CurrentLogin String login) {
    byte[] content = reports.exportSnapshot(login);
    String fileName = fileNamer.nameFor(login, JSON_EXTENSION);
    return attachment(content, MediaType.APPLICATION_JSON, fileName);
  }

  /** Отдаёт операции CSV-файлом для скачивания. */
  @GetMapping(ApiPaths.EXPORT + ApiPaths.OPERATIONS_CSV)
  public ResponseEntity<byte[]> exportOperations(@CurrentLogin String login) {
    byte[] content = reports.exportOperationsCsv(login);
    String fileName = fileNamer.nameFor(login, CSV_EXTENSION);
    return attachment(content, CSV_MEDIA_TYPE, fileName);
  }

  /** Заменяет кошелёк снимком из тела запроса; тело — содержимое JSON-файла снимка. */
  @PostMapping(ApiPaths.IMPORT_SNAPSHOT)
  public ImportResponse importSnapshot(@CurrentLogin String login, @RequestBody byte[] content) {
    ImportResultDto result = reports.importSnapshot(login, content);
    wallets.saveChanges();
    return mapper.toResponse(result);
  }

  private ResponseEntity<byte[]> attachment(byte[] content, MediaType type, String fileName) {
    ContentDisposition disposition = ContentDisposition.attachment().filename(fileName).build();
    return ResponseEntity.ok()
        .contentType(type)
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .body(content);
  }
}
