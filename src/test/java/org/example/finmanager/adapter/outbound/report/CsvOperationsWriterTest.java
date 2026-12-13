package org.example.finmanager.adapter.outbound.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.example.finmanager.application.dto.model.OperationDto;
import org.example.finmanager.application.dto.model.OperationType;
import org.junit.jupiter.api.Test;

public class CsvOperationsWriterTest {

  private static final String BOM = String.valueOf((char) 0xFEFF);
  private static final String CRLF = "\r\n";
  private static final String HEADER = "date;type;category;amount;counterparty;comment";
  private static final LocalDate DATE = LocalDate.of(2026, 11, 8);

  private final CsvOperationsWriter writer = new CsvOperationsWriter();

  @Test
  public void contentStartsWithBomAndHeaderAndUsesCrlf() {
    OperationDto operation = operation(OperationType.EXPENSE, "Food", "300.00", null, null);

    byte[] content = writer.render(List.of(operation));

    assertThat(text(content))
        .isEqualTo(BOM + HEADER + CRLF + "08.11.2026;EXPENSE;Food;300.00;;" + CRLF);
  }

  @Test
  public void bytesStartWithTheUtf8Bom() {
    byte[] bytes = writer.render(List.of());

    assertThat(bytes[0]).isEqualTo((byte) 0xEF);
    assertThat(bytes[1]).isEqualTo((byte) 0xBB);
    assertThat(bytes[2]).isEqualTo((byte) 0xBF);
  }

  @Test
  public void emptyWalletGivesOnlyTheHeader() {
    assertThat(text(writer.render(List.of()))).isEqualTo(BOM + HEADER + CRLF);
  }

  @Test
  public void counterpartyAndCommentAreWritten() {
    OperationDto operation = operation(OperationType.INCOME, "Transfers", "12.5", "bob", "gift");

    byte[] content = writer.render(List.of(operation));

    assertThat(text(content)).contains("08.11.2026;INCOME;Transfers;12.5;bob;gift" + CRLF);
  }

  @Test
  public void valuesWithSeparatorsQuotesOrLineBreaksAreQuoted() {
    String comment = "a;b \"c\"" + System.lineSeparator() + "d";
    OperationDto operation = operation(OperationType.EXPENSE, "Food", "1", null, comment);

    byte[] content = writer.render(List.of(operation));

    String expectedComment = "\"a;b \"\"c\"\"" + System.lineSeparator() + "d\"";
    assertThat(text(content)).contains(";1;;" + expectedComment + CRLF);
  }

  @Test
  public void cyrillicTextSurvivesAsUtf8() {
    String comment = "пример";
    OperationDto operation = operation(OperationType.EXPENSE, "Food", "1", null, comment);

    byte[] content = writer.render(List.of(operation));

    assertThat(text(content)).contains(comment);
  }

  @Test
  public void operationsKeepTheirOrder() {
    OperationDto first = operation(OperationType.EXPENSE, "Food", "1", null, null);
    OperationDto second = operation(OperationType.INCOME, "Salary", "2", null, null);

    byte[] content = writer.render(List.of(first, second));

    assertThat(text(content)).containsSubsequence("EXPENSE;Food", "INCOME;Salary");
  }

  private String text(byte[] content) {
    return new String(content, StandardCharsets.UTF_8);
  }

  private OperationDto operation(
      OperationType type, String category, String amount, String counterparty, String comment) {
    return new OperationDto(type, category, new BigDecimal(amount), DATE, comment, counterparty);
  }
}
