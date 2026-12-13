package org.example.finmanager.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.example.finmanager.RefusalAssert;
import org.example.finmanager.application.dto.model.CategoryDto;
import org.example.finmanager.application.dto.model.OperationDto;
import org.example.finmanager.application.dto.model.OperationType;
import org.example.finmanager.application.dto.model.WalletDto;
import org.example.finmanager.application.dto.result.BudgetExceededAlert;
import org.example.finmanager.application.dto.result.ImportResultDto;
import org.example.finmanager.application.exception.ApplicationException;
import org.example.finmanager.application.exception.ErrorCode;
import org.example.finmanager.application.exception.StorageFormatException;
import org.junit.jupiter.api.Test;

public class ReportServiceTest {

  private static final String ALICE = "alice";
  private static final String BOB = "bob";
  private static final Path SOURCE = Path.of("snapshot");

  private final FakeWalletPort wallets = new FakeWalletPort();
  private final FakeReportFiles files = new FakeReportFiles();
  private final ReportService service =
      new ReportService(wallets, new AlertService(), files, files);

  @Test
  public void exportEncodesTheCurrentWallet() {
    WalletDto wallet = FrExample.wallet();
    wallets.save(wallet);

    byte[] content = service.exportSnapshot(ALICE);

    assertThat(files.snapshot(content)).isEqualTo(wallet);
  }

  @Test
  public void exportOfNewUserEncodesEmptyWallet() {
    byte[] content = service.exportSnapshot(ALICE);

    assertThat(files.snapshot(content).operations()).isEmpty();
  }

  @Test
  public void csvExportPassesAllOperationsOfTheWallet() {
    wallets.save(FrExample.wallet());

    byte[] content = service.exportOperationsCsv(ALICE);

    assertThat(content).isNotEmpty();
    assertThat(files.csvOperations()).isEqualTo(FrExample.wallet().operations());
  }

  @Test
  public void csvExportOfAnEmptyWalletIsAllowed() {
    byte[] content = service.exportOperationsCsv(ALICE);

    assertThat(content).isNotEmpty();
    assertThat(files.csvOperations()).isEmpty();
  }

  @Test
  public void importReplacesTheWalletAndReportsWhatWasLoaded() {
    byte[] content = files.putSnapshot(FrExample.wallet());

    ImportResultDto result = service.importSnapshot(ALICE, content);

    assertThat(result.categoryCount()).isEqualTo(FrExample.wallet().categories().size());
    assertThat(result.budgetCount()).isEqualTo(3);
    assertThat(result.operationCount()).isEqualTo(8);
    assertThat(result.ownerMismatch()).isFalse();
    assertThat(wallets.get(ALICE).operations()).hasSize(8);
  }

  @Test
  public void importTakesTheOwnerFromTheLoggedInUserAndNotesTheMismatch() {
    byte[] content = files.putSnapshot(FrExample.wallet().toBuilder().owner(BOB).build());

    ImportResultDto result = service.importSnapshot(ALICE, content);

    assertThat(result.ownerMismatch()).isTrue();
    assertThat(result.originalOwner()).isEqualTo(BOB);
    assertThat(wallets.get(ALICE).owner()).isEqualTo(ALICE);
  }

  @Test
  public void snapshotWithoutOwnerHasNoMismatch() {
    byte[] content = files.putSnapshot(FrExample.wallet().toBuilder().owner(null).build());

    ImportResultDto result = service.importSnapshot(ALICE, content);

    assertThat(result.ownerMismatch()).isFalse();
    assertThat(result.originalOwner()).isNull();
  }

  @Test
  public void importAddsSystemCategoriesMissingFromTheSnapshot() {
    WalletDto bare =
        new WalletDto(
            ALICE,
            List.of(new CategoryDto("Food", OperationType.EXPENSE)),
            List.of(),
            List.of());
    byte[] content = files.putSnapshot(bare);

    service.importSnapshot(ALICE, content);

    assertThat(wallets.get(ALICE).categories())
        .extracting(CategoryDto::name)
        .contains("Food", "Transfers");
  }

  @Test
  public void importReturnsAlertsOfTheImportedWallet() {
    byte[] content = files.putSnapshot(overspentWallet());

    ImportResultDto result = service.importSnapshot(ALICE, content);

    assertThat(result.alerts()).hasAtLeastOneElementOfType(BudgetExceededAlert.class);
  }

  @Test
  public void invalidSnapshotIsRejectedAndTheWalletStaysUntouched() {
    WalletDto before = FrExample.wallet();
    wallets.save(before);
    OperationDto unknownCategory = FrExample.operation(OperationType.EXPENSE, "Nowhere", "5");
    WalletDto broken = before.toBuilder().operations(List.of(unknownCategory)).build();
    byte[] content = files.putSnapshot(broken);

    assertThatThrownBy(() -> service.importSnapshot(ALICE, content))
        .isInstanceOfSatisfying(
            ApplicationException.class,
            e -> {
              assertThat(e.getCode()).isEqualTo(ErrorCode.IMPORT_INVALID);
              assertThat(e.getArgs().get(0)).isEqualTo(1);
              assertThat(e.getArgs().get(1).toString()).contains("Nowhere");
            });
    assertThat(wallets.get(ALICE)).isEqualTo(before);
  }

  @Test
  public void atMostTenProblemsAreListed() {
    List<OperationDto> broken =
        IntStream.range(0, 15)
            .mapToObj(index -> FrExample.operation(OperationType.EXPENSE, "Nowhere", "5"))
            .toList();
    byte[] content = files.putSnapshot(FrExample.wallet().toBuilder().operations(broken).build());

    assertThatThrownBy(() -> service.importSnapshot(ALICE, content))
        .isInstanceOfSatisfying(
            ApplicationException.class, e -> assertThat(e.getArgs().get(0)).isEqualTo(10));
  }

  @Test
  public void malformedFileIsReportedAsAnInvalidSnapshot() {
    byte[] content = files.putSnapshot(FrExample.wallet());
    files.failWith(new StorageFormatException(SOURCE, "not json"));

    assertThatThrownBy(() -> service.importSnapshot(ALICE, content))
        .isInstanceOfSatisfying(
            ApplicationException.class,
            e -> {
              assertThat(e.getCode()).isEqualTo(ErrorCode.IMPORT_INVALID);
              assertThat(e.getArgs().get(1).toString()).contains("not json");
            });
  }

  private WalletDto overspentWallet() {
    WalletDto wallet = FrExample.wallet();
    OperationDto extra = FrExample.operation(OperationType.EXPENSE, "Food", "9000");
    List<OperationDto> operations = new ArrayList<>(wallet.operations());
    operations.add(extra);
    return wallet.toBuilder().operations(operations).build();
  }
}
