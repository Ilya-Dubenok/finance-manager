package org.example.finmanager.adapter.inbound.web.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

public class MutationLockInterceptorTest {

  private static final long SHORT_WAIT_MILLIS = 300;
  private static final long LONG_WAIT_SECONDS = 10;

  private final MutationLockInterceptor interceptor = new MutationLockInterceptor();
  private final MockHttpServletResponse response = new MockHttpServletResponse();

  @Test
  public void secondMutationWaitsUntilTheFirstOneCompletes() throws Exception {
    MockHttpServletRequest first = new MockHttpServletRequest("POST", "/api/operations");
    interceptor.preHandle(first, response, new Object());

    CompletableFuture<Void> second =
        CompletableFuture.runAsync(
            () ->
                interceptor.preHandle(
                    new MockHttpServletRequest("PUT", "/api/budgets"),
                    new MockHttpServletResponse(),
                    new Object()));
    assertThat(waits(second)).isTrue();

    interceptor.afterCompletion(first, response, new Object(), null);

    second.get(LONG_WAIT_SECONDS, TimeUnit.SECONDS);
  }

  @Test
  public void readsDoNotTakeTheLock() throws Exception {
    MockHttpServletRequest write = new MockHttpServletRequest("POST", "/api/operations");
    interceptor.preHandle(write, response, new Object());

    CompletableFuture<Boolean> read =
        CompletableFuture.supplyAsync(
            () ->
                interceptor.preHandle(
                    new MockHttpServletRequest("GET", "/api/me"),
                    new MockHttpServletResponse(),
                    new Object()));

    assertThat(read.get(LONG_WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
    interceptor.afterCompletion(write, response, new Object(), null);
  }

  @Test
  public void completionOfRequestThatNeverLockedDoesNothing() {
    MockHttpServletRequest read = new MockHttpServletRequest("GET", "/api/me");

    interceptor.afterCompletion(read, response, new Object(), null);

    MockHttpServletRequest write = new MockHttpServletRequest("DELETE", "/api/budgets");
    interceptor.afterCompletion(write, response, new Object(), null);
    assertThat(interceptor.preHandle(write, response, new Object())).isTrue();
  }

  private boolean waits(CompletableFuture<Void> future) {
    try {
      future.get(SHORT_WAIT_MILLIS, TimeUnit.MILLISECONDS);
      return false;
    } catch (TimeoutException e) {
      return true;
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
}
