package org.example.finmanager.application.service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.example.finmanager.application.dto.model.OperationDto;
import org.example.finmanager.application.dto.model.WalletDto;
import org.example.finmanager.application.port.outbound.OperationsCsvOutboundPort;
import org.example.finmanager.application.port.outbound.SnapshotCodecOutboundPort;

/**
 * Тестовое кодирование снимков и CSV: «содержимое» — ключ, по которому в памяти лежит кошелёк.
 * CSV запоминает переданные операции. Ошибку любого вызова задаёт тест.
 */
public class FakeReportFiles implements SnapshotCodecOutboundPort, OperationsCsvOutboundPort {

  private static final String CSV_CONTENT = "csv";

  private final Map<String, WalletDto> snapshots = new HashMap<>();
  private final List<OperationDto> csvOperations = new ArrayList<>();
  private RuntimeException failure;

  @Override
  public byte[] encode(WalletDto wallet) {
    failIfAsked();
    return putSnapshot(wallet);
  }

  @Override
  public WalletDto decode(byte[] content) {
    failIfAsked();
    return snapshots.get(new String(content, StandardCharsets.UTF_8));
  }

  @Override
  public byte[] render(List<OperationDto> operations) {
    failIfAsked();
    csvOperations.clear();
    csvOperations.addAll(operations);
    return CSV_CONTENT.getBytes(StandardCharsets.UTF_8);
  }

  /** Кладёт снимок и возвращает его «содержимое». */
  public byte[] putSnapshot(WalletDto wallet) {
    String key = "snapshot-" + snapshots.size();
    snapshots.put(key, wallet);
    return key.getBytes(StandardCharsets.UTF_8);
  }

  /** Возвращает кошелёк, закодированный в «содержимое». */
  public WalletDto snapshot(byte[] content) {
    return snapshots.get(new String(content, StandardCharsets.UTF_8));
  }

  /** Возвращает операции, переданные в CSV последним вызовом. */
  public List<OperationDto> csvOperations() {
    return List.copyOf(csvOperations);
  }

  /** Заставляет любой следующий вызов падать с заданным исключением. */
  public void failWith(RuntimeException exception) {
    this.failure = exception;
  }

  private void failIfAsked() {
    if (failure != null) {
      throw failure;
    }
  }
}
