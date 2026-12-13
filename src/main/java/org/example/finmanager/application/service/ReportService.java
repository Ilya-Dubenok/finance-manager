package org.example.finmanager.application.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.finmanager.application.dto.model.WalletDto;
import org.example.finmanager.application.dto.result.AlertDto;
import org.example.finmanager.application.dto.result.ImportResultDto;
import org.example.finmanager.application.exception.ApplicationException;
import org.example.finmanager.application.exception.ErrorCode;
import org.example.finmanager.application.exception.StorageFormatException;
import org.example.finmanager.application.port.inbound.AlertPort;
import org.example.finmanager.application.port.inbound.ReportPort;
import org.example.finmanager.application.port.inbound.WalletPort;
import org.example.finmanager.application.port.outbound.OperationsCsvOutboundPort;
import org.example.finmanager.application.port.outbound.SnapshotCodecOutboundPort;
import org.springframework.stereotype.Service;

/** Экспорт снимка и операций, импорт снимка. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService implements ReportPort {

  private static final int MAX_REPORTED_PROBLEMS = 10;
  private static final String PROBLEM_PREFIX = "- ";

  private final WalletPort wallets;
  private final AlertPort alerts;
  private final SnapshotCodecOutboundPort snapshots;
  private final OperationsCsvOutboundPort csv;

  @Override
  public byte[] exportSnapshot(String login) {
    byte[] content = snapshots.encode(wallets.get(login));
    log.info("Exported the snapshot of '{}'", login);
    return content;
  }

  @Override
  public byte[] exportOperationsCsv(String login) {
    byte[] content = csv.render(wallets.get(login).operations());
    log.info("Exported the operations of '{}'", login);
    return content;
  }

  @Override
  public ImportResultDto importSnapshot(String login, byte[] content) {
    WalletDto snapshot = decode(content);
    WalletDto candidate =
        WalletRules.withSystemCategories(snapshot.toBuilder().owner(login).build());
    List<String> problems = WalletValidator.validate(candidate);
    if (!problems.isEmpty()) {
      throw invalid(problems);
    }

    wallets.save(candidate);
    log.info("Imported a snapshot into the wallet of '{}'", login);
    List<AlertDto> importAlerts = alerts.checkAll(candidate);
    String originalOwner = snapshot.owner();
    boolean mismatch = originalOwner != null && !originalOwner.equals(login);
    return new ImportResultDto(
        snapshot.categories().size(),
        snapshot.budgets().size(),
        snapshot.operations().size(),
        originalOwner,
        mismatch,
        importAlerts);
  }

  private WalletDto decode(byte[] content) {
    try {
      return snapshots.decode(content);
    } catch (StorageFormatException e) {
      throw invalid(List.of(e.getMessage()));
    }
  }

  private ApplicationException invalid(List<String> problems) {
    int shown = Math.min(problems.size(), MAX_REPORTED_PROBLEMS);
    StringBuilder lines = new StringBuilder();
    for (String problem : problems.subList(0, shown)) {
      lines.append(System.lineSeparator()).append(PROBLEM_PREFIX).append(problem);
    }
    return new ApplicationException(ErrorCode.IMPORT_INVALID, shown, lines.toString());
  }
}
