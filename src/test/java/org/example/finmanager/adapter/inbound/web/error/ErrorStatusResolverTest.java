package org.example.finmanager.adapter.inbound.web.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.example.finmanager.application.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpStatus;

public class ErrorStatusResolverTest {

  @ParameterizedTest
  @EnumSource(ErrorCode.class)
  public void everyCodeHasAnErrorStatus(ErrorCode code) {
    HttpStatus status = ErrorStatusResolver.statusOf(code);

    assertThat(status.isError()).isTrue();
  }

  @Test
  public void statusesFollowTheKindOfRefusal() {
    assertThat(ErrorStatusResolver.statusOf(ErrorCode.INVALID_CREDENTIALS))
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(ErrorStatusResolver.statusOf(ErrorCode.CATEGORY_NOT_FOUND))
        .isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(ErrorStatusResolver.statusOf(ErrorCode.CATEGORY_ALREADY_EXISTS))
        .isEqualTo(HttpStatus.CONFLICT);
    assertThat(ErrorStatusResolver.statusOf(ErrorCode.INSUFFICIENT_FUNDS))
        .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    assertThat(ErrorStatusResolver.statusOf(ErrorCode.AMOUNT_NOT_POSITIVE))
        .isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(ErrorStatusResolver.statusOf(ErrorCode.SAVE_FAILED))
        .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
  }
}
