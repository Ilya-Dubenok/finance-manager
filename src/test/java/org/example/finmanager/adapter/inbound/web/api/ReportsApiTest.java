package org.example.finmanager.adapter.inbound.web.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

public class ReportsApiTest extends ApiTestSupport {

  private static final String SNAPSHOT = "/api/export/snapshot";
  private static final String CSV = "/api/export/operations.csv";
  private static final String IMPORT = "/api/import/snapshot";
  private static final String BOM = String.valueOf((char) 0xFEFF);

  @Test
  public void exportedSnapshotCanBeImportedByAnotherUser() throws Exception {
    prepareWalletOf("exporter");

    MvcResult exported =
        get("exporter", SNAPSHOT)
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
            .andReturn();
    String disposition = exported.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION);
    assertThat(disposition).startsWith("attachment").contains("exporter-").contains(".json");
    String snapshot = exported.getResponse().getContentAsString(StandardCharsets.UTF_8);

    post("importer", IMPORT, snapshot)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.operationCount").value(1))
        .andExpect(jsonPath("$.originalOwner").value("exporter"))
        .andExpect(jsonPath("$.ownerMismatch").value(true));
    get("importer", "/api/me").andExpect(jsonPath("$.balance").value(250.0));
    get("importer", "/api/operations").andExpect(jsonPath("$[0].category").value("Salary"));
  }

  @Test
  public void csvExportIsAnAttachmentWithBomAndHeader() throws Exception {
    prepareWalletOf("csvexporter");

    MvcResult exported =
        get("csvexporter", CSV)
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "text/csv;charset=UTF-8"))
            .andReturn();

    String disposition = exported.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION);
    assertThat(disposition).contains("csvexporter-").contains(".csv");
    String csv = exported.getResponse().getContentAsString(StandardCharsets.UTF_8);
    assertThat(csv).startsWith(BOM + "date;type;category;amount;counterparty;comment");
    assertThat(csv).contains(";INCOME;Salary;250.00;;");
  }

  @Test
  public void anUnreadableSnapshotIsRejectedAndTheWalletStaysUntouched() throws Exception {
    post("racer", IMPORT, "this is not a snapshot")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorId").value("B-117"));
    post("racer", IMPORT, "{\"version\": 99}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorId").value("B-117"));
    get("racer", "/api/operations").andExpect(jsonPath("$").isEmpty());
  }

  @Test
  public void emptyImportBodyIsBadRequest() throws Exception {
    mvc.perform(as("racer", MockMvcRequestBuilders.post(IMPORT)))
        .andExpect(status().isBadRequest());
  }

  private void prepareWalletOf(String login) throws Exception {
    post(login, "/api/categories", "{\"type\": \"INCOME\", \"name\": \"Salary\"}");
    post(
        login,
        "/api/operations",
        "{\"type\": \"INCOME\", \"category\": \"Salary\", \"amount\": 250, "
            + "\"date\": \"2026-11-05\"}");
  }
}
