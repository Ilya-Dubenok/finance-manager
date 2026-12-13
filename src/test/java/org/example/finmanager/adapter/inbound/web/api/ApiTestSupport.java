package org.example.finmanager.adapter.inbound.web.api;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import org.example.finmanager.config.AppProperties;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Основа сквозных тестов HTTP API: приложение поднимается целиком, данные лежат во временном
 * каталоге. Пользователи заданы заранее, у каждого пароль {@code pw-<логин>}. Контекст свой у
 * каждого класса (иначе кэш Spring отдал бы второму классу каталог первого), но общий для его
 * тестов, поэтому каждый тест берёт «своего» пользователя, чтобы тесты не мешали друг другу.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
public abstract class ApiTestSupport {

  protected static final List<String> USERS =
      List.of(
          "reader", "writer", "payer", "payee", "exporter", "csvexporter", "importer", "racer",
          "failer", "budgeter", "editor");

  private static final String USERS_FILE_NAME = "users.properties";
  private static final String PASSWORD_PREFIX = "pw-";

  @TempDir protected static Path dataDir;

  @Autowired protected MockMvc mvc;

  /** Пишет файл пользователей до запуска контекста и сообщает приложению каталог данных. */
  @DynamicPropertySource
  public static void dataDirectory(DynamicPropertyRegistry registry) {
    StringBuilder users = new StringBuilder();
    for (String login : USERS) {
      users.append(login).append('=').append(passwordOf(login)).append('\n');
    }
    try {
      Files.writeString(dataDir.resolve(USERS_FILE_NAME), users, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    registry.add(AppProperties.DATA_DIR_PROPERTY, dataDir::toString);
  }

  protected static String passwordOf(String login) {
    return PASSWORD_PREFIX + login;
  }

  protected String basic(String login, String password) {
    String credentials = login + ':' + password;
    byte[] bytes = credentials.getBytes(StandardCharsets.UTF_8);
    return "Basic " + Base64.getEncoder().encodeToString(bytes);
  }

  protected ResultActions get(String login, String url) throws Exception {
    return mvc.perform(as(login, MockMvcRequestBuilders.get(url)));
  }

  protected ResultActions delete(String login, String url) throws Exception {
    return mvc.perform(as(login, MockMvcRequestBuilders.delete(url)));
  }

  protected ResultActions post(String login, String url, String json) throws Exception {
    return mvc.perform(withJson(as(login, MockMvcRequestBuilders.post(url)), json));
  }

  protected ResultActions put(String login, String url, String json) throws Exception {
    return mvc.perform(withJson(as(login, MockMvcRequestBuilders.put(url)), json));
  }

  protected ResultActions patch(String login, String url, String json) throws Exception {
    return mvc.perform(withJson(as(login, MockMvcRequestBuilders.patch(url)), json));
  }

  protected MockHttpServletRequestBuilder as(String login, MockHttpServletRequestBuilder request) {
    return request.header(HttpHeaders.AUTHORIZATION, basic(login, passwordOf(login)));
  }

  private MockHttpServletRequestBuilder withJson(
      MockHttpServletRequestBuilder request, String json) {
    return request.contentType(MediaType.APPLICATION_JSON).content(json);
  }
}
