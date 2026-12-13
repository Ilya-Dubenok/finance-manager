package org.example.finmanager.adapter.inbound.web.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

public class ConcurrencyApiTest extends ApiTestSupport {

  private static final int REQUESTS = 40;
  private static final int THREADS = 8;
  private static final long TIMEOUT_SECONDS = 60;

  @Test
  public void parallelOperationsOfOneUserAreAllKept() throws Exception {
    String login = "racer";
    post(login, "/api/categories", "{\"type\": \"INCOME\", \"name\": \"Salary\"}")
        .andExpect(status().isCreated());
    String body =
        "{\"type\": \"INCOME\", \"category\": \"Salary\", \"amount\": 1, \"date\": \"2026-11-01\"}";
    ExecutorService pool = Executors.newFixedThreadPool(THREADS);
    try {
      List<Future<Integer>> results = new ArrayList<>();
      for (int index = 0; index < REQUESTS; index++) {
        Callable<Integer> request =
            () -> post(login, "/api/operations", body).andReturn().getResponse().getStatus();
        results.add(pool.submit(request));
      }
      for (Future<Integer> result : results) {
        assertThat(result.get(TIMEOUT_SECONDS, TimeUnit.SECONDS)).isEqualTo(201);
      }
    } finally {
      pool.shutdownNow();
    }

    get(login, "/api/operations").andExpect(jsonPath("$.length()").value(REQUESTS));
    get(login, "/api/me").andExpect(jsonPath("$.balance").value((double) REQUESTS));
  }
}
