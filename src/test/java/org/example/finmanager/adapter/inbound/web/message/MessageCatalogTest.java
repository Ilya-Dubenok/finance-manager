package org.example.finmanager.adapter.inbound.web.message;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.example.finmanager.application.dto.model.OperationType;
import org.example.finmanager.application.exception.ApplicationException;
import org.example.finmanager.application.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

public class MessageCatalogTest {

  private final MessageCatalog messages = new MessageCatalog();

  @ParameterizedTest
  @EnumSource(ErrorCode.class)
  public void everyErrorCodeHasMessage(ErrorCode code) {
    Object[] args = {"a", "b", "c", "d"};

    String text = messages.describe(new ApplicationException(code, args));

    assertThat(text).isNotBlank();
  }

  @Test
  public void moneyIsGroupedAndHasTwoDecimals() {
    String text = messages.get(MessageKeys.ALERT_EXPENSES_EXCEED_INCOME,
        new BigDecimal("8300"), new BigDecimal("5000.5"));

    assertThat(text).isEqualTo("Expenses (8,300.00) exceed income (5,000.50).");
  }

  @Test
  public void collectionsAreJoinedWithCommas() {
    String text =
        messages.describe(
            new ApplicationException(ErrorCode.CATEGORY_NOT_FOUND, "X", List.of("Food", "Rent")));

    assertThat(text).isEqualTo("Category \"X\" not found. Available categories: Food, Rent.");
  }

  @Test
  public void datesAndTypesUseTheInterfaceFormat() {
    assertThat(DateFormatter.format(LocalDate.of(2026, 11, 8))).isEqualTo("08.11.2026");
    assertThat(TypeFormatter.format(OperationType.INCOME)).isEqualTo("income");
  }
}
