package org.example.finmanager.adapter.inbound.web.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

public class WalletApiTest extends ApiTestSupport {

  private static final String OPERATIONS = "/api/operations";
  private static final String CATEGORIES = "/api/categories";
  private static final String BUDGETS = "/api/budgets";
  private static final String TRANSFERS = "/api/transfers";
  private static final String SUMMARY = "/api/statistics/summary";
  private static final String TOTALS = "/api/statistics/totals";
  private static final String ME = "/api/me";

  @Test
  public void spendingScenarioWithBudgetAlert() throws Exception {
    String login = "writer";
    post(login, CATEGORIES, category("INCOME", "Salary")).andExpect(status().isCreated());
    post(login, CATEGORIES, category("EXPENSE", "Food")).andExpect(status().isCreated());
    post(login, OPERATIONS, operation("INCOME", "Salary", "5000", "2026-11-01"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.operation.amount").value(5000.0))
        .andExpect(jsonPath("$.operation.date").value("2026-11-01"))
        .andExpect(jsonPath("$.alerts").isEmpty());
    put(login, BUDGETS, "{\"category\": \"Food\", \"limit\": 1000}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status.remaining").value(1000.0))
        .andExpect(jsonPath("$.alerts").isEmpty());

    post(login, OPERATIONS, operation("EXPENSE", "Food", "1500", "2026-11-02"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.alerts[0].type").value("BUDGET_EXCEEDED"))
        .andExpect(jsonPath("$.alerts[0].category").value("Food"))
        .andExpect(jsonPath("$.alerts[0].spent").value(1500.0))
        .andExpect(jsonPath("$.alerts[0].message").value(
            "Budget limit exceeded for category \"Food\": spent 1,500.00 against a limit of "
                + "1,000.00 (over by 500.00)."));

    get(login, ME).andExpect(jsonPath("$.balance").value(3500.0));
    get(login, OPERATIONS)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].category").value("Salary"));
    get(login, OPERATIONS + "?from=2026-11-02&to=2026-11-30")
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].category").value("Food"));
    get(login, SUMMARY)
        .andExpect(jsonPath("$.totalIncome").value(5000.0))
        .andExpect(jsonPath("$.totalExpense").value(1500.0))
        .andExpect(jsonPath("$.balance").value(3500.0))
        .andExpect(jsonPath("$.budgets[0].category").value("Food"))
        .andExpect(jsonPath("$.alerts[0].type").value("BUDGET_EXCEEDED"));
    get(login, TOTALS + "?categories=Food&categories=Nowhere")
        .andExpect(jsonPath("$.expenseTotal").value(1500.0))
        .andExpect(jsonPath("$.notFound[0]").value("Nowhere"));
  }

  @Test
  public void expensesAboveIncomeRaiseTheSecondAlert() throws Exception {
    String login = "budgeter";
    post(login, CATEGORIES, category("EXPENSE", "Rent")).andExpect(status().isCreated());

    post(login, OPERATIONS, operation("EXPENSE", "Rent", "10", null))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.alerts[0].type").value("EXPENSES_EXCEED_INCOME"))
        .andExpect(jsonPath("$.alerts[0].income").value(0))
        .andExpect(jsonPath("$.alerts[0].expense").value(10.0));
  }

  @Test
  public void categoriesCanBeCreatedRenamedAndDeleted() throws Exception {
    String login = "editor";
    post(login, CATEGORIES, category("EXPENSE", "Trips / fun"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.name").value("Trips / fun"));

    patch(login, CATEGORIES + "?type=EXPENSE&name=Trips / fun", "{\"newName\": \"Travel\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Travel"));
    get(login, CATEGORIES)
        .andExpect(jsonPath("$[?(@.name == 'Travel')].type").value("EXPENSE"))
        .andExpect(
            jsonPath("$[?(@.name == 'Transfers' && @.type == 'EXPENSE')].system").value(true));

    delete(login, CATEGORIES + "?type=EXPENSE&name=Travel").andExpect(status().isNoContent());
    get(login, CATEGORIES).andExpect(jsonPath("$[?(@.name == 'Travel')]").isEmpty());
  }

  @Test
  public void budgetCanBeRemovedAndRemovingItTwiceIsNotFound() throws Exception {
    String login = "editor";
    post(login, CATEGORIES, category("EXPENSE", "Fun")).andExpect(status().isCreated());
    put(login, BUDGETS, "{\"category\": \"Fun\", \"limit\": 20.50}").andExpect(status().isOk());

    delete(login, BUDGETS + "?category=Fun").andExpect(status().isNoContent());
    delete(login, BUDGETS + "?category=Fun")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.errorId").value("B-110"));
  }

  @Test
  public void transferMovesMoneyBetweenTwoUsers() throws Exception {
    post("payer", CATEGORIES, category("INCOME", "Salary")).andExpect(status().isCreated());
    post("payer", OPERATIONS, operation("INCOME", "Salary", "100", null))
        .andExpect(status().isCreated());

    post("payer", TRANSFERS, "{\"toLogin\": \"payee\", \"amount\": 40, \"comment\": \"lunch\"}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.toLogin").value("payee"))
        .andExpect(jsonPath("$.operation.category").value("Transfers"))
        .andExpect(jsonPath("$.operation.counterparty").value("payee"));

    get("payer", ME).andExpect(jsonPath("$.balance").value(60.0));
    get("payee", ME).andExpect(jsonPath("$.balance").value(40.0));
  }

  @Test
  public void transferIsRefusedWithTheRightStatuses() throws Exception {
    String login = "failer";
    post(login, TRANSFERS, "{\"toLogin\": \"payee\", \"amount\": 5}")
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.errorId").value("B-104"));
    post(login, TRANSFERS, "{\"toLogin\": \"nobody\", \"amount\": 5}")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.errorId").value("B-102"));
    post(login, TRANSFERS, "{\"toLogin\": \"failer\", \"amount\": 5}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorId").value("B-103"));
  }

  @Test
  public void refusalsOfTheServicesBecomeProblemDetails() throws Exception {
    String login = "failer";
    post(login, CATEGORIES, category("EXPENSE", "Food")).andExpect(status().isCreated());

    post(login, CATEGORIES, category("EXPENSE", "food"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorId").value("B-106"));
    post(login, OPERATIONS, operation("EXPENSE", "Nowhere", "5", null))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.errorId").value("B-105"));
    post(login, OPERATIONS, operation("EXPENSE", "Food", "1.234", null))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorId").value("E-005"))
        .andExpect(jsonPath("$.detail").value(
            "The amount cannot have more than two decimal places."));
    post(login, OPERATIONS, operation("EXPENSE", "Food", "5", "2999-01-01"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorId").value("E-008"));
    post(login, OPERATIONS, "{\"type\": \"EXPENSE\", \"category\": \"Food\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorId").value("E-001"));
    post(login, OPERATIONS, operation("EXPENSE", "Food", "5", null))
        .andExpect(status().isCreated());
    delete(login, CATEGORIES + "?type=EXPENSE&name=Food")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorId").value("B-108"));
  }

  @Test
  public void brokenRequestsAreBadRequests() throws Exception {
    String login = "failer";
    post(login, OPERATIONS, "{not json").andExpect(status().isBadRequest());
    post(login, OPERATIONS, "{\"category\": \"Food\", \"amount\": 5}")
        .andExpect(status().isBadRequest());
    post(login, OPERATIONS, "{\"type\": \"LOAN\", \"category\": \"Food\", \"amount\": 5}")
        .andExpect(status().isBadRequest());
    delete(login, CATEGORIES + "?type=LOAN&name=Food").andExpect(status().isBadRequest());
    delete(login, CATEGORIES + "?type=EXPENSE").andExpect(status().isBadRequest());
    get(login, OPERATIONS + "?from=yesterday").andExpect(status().isBadRequest());
    get(login, OPERATIONS + "?from=2026-12-01&to=2026-11-01")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorId").value("E-009"));
  }

  @Test
  public void successfulChangeIsOnDiskBeforeTheResponseIsSent() throws Exception {
    String login = "reader";
    post(login, CATEGORIES, category("EXPENSE", "Gifts")).andExpect(status().isCreated());

    Path file = dataDir.resolve("wallets").resolve(login + ".json");
    assertThat(file).exists();
    assertThat(read(file)).contains("Gifts");
  }

  @Test
  public void refusedRequestDoesNotBlockTheNextOne() throws Exception {
    String login = "failer";

    post(login, CATEGORIES, category("EXPENSE", "")).andExpect(status().isBadRequest());
    post(login, CATEGORIES, category("EXPENSE", "After failure")).andExpect(status().isCreated());
  }

  private String category(String type, String name) {
    return "{\"type\": \"%s\", \"name\": \"%s\"}".formatted(type, name);
  }

  private String operation(String type, String category, String amount, String date) {
    String dateField = date == null ? "" : ", \"date\": \"%s\"".formatted(date);
    return "{\"type\": \"%s\", \"category\": \"%s\", \"amount\": %s%s}"
        .formatted(type, category, amount, dateField);
  }

  private String read(Path file) throws IOException {
    return Files.readString(file);
  }
}
