package org.example.finmanager.adapter.inbound.web.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import org.example.finmanager.application.dto.result.AuthenticatedUserDto;
import org.example.finmanager.application.exception.ApplicationException;
import org.example.finmanager.application.exception.ErrorCode;
import org.example.finmanager.application.port.inbound.UserAccessPort;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

public class BasicAuthInterceptorTest {

  private static final String LOGIN = "alice";
  private static final String PASSWORD = "p:a:ss word";

  private final Map<String, String> users = Map.of(LOGIN, PASSWORD);
  private final UserAccessPort userAccess =
      new UserAccessPort() {
        @Override
        public AuthenticatedUserDto login(String login, String password) {
          if (!password.equals(users.get(login))) {
            throw new ApplicationException(ErrorCode.INVALID_CREDENTIALS);
          }
          return new AuthenticatedUserDto(login);
        }

        @Override
        public boolean userExists(String login) {
          return users.containsKey(login);
        }
      };
  private final BasicAuthInterceptor interceptor = new BasicAuthInterceptor(userAccess);
  private final MockHttpServletResponse response = new MockHttpServletResponse();

  @Test
  public void validCredentialsStoreTheLoginInTheRequest() {
    MockHttpServletRequest request = requestWith(header(LOGIN, PASSWORD));

    boolean proceed = interceptor.preHandle(request, response, new Object());

    assertThat(proceed).isTrue();
    assertThat(request.getAttribute(BasicAuthInterceptor.LOGIN_ATTRIBUTE)).isEqualTo(LOGIN);
  }

  @Test
  public void schemeNameIsCaseInsensitive() {
    String lower = header(LOGIN, PASSWORD).replaceFirst("Basic", "basic");

    boolean proceed = interceptor.preHandle(requestWith(lower), response, new Object());

    assertThat(proceed).isTrue();
  }

  @Test
  public void wrongPasswordIsRefusedByTheService() {
    MockHttpServletRequest request = requestWith(header(LOGIN, "wrong"));

    assertInvalidCredentials(request);
  }

  @Test
  public void missingHeaderIsInvalidCredentials() {
    assertInvalidCredentials(new MockHttpServletRequest());
  }

  @Test
  public void otherSchemesAndBrokenHeadersAreInvalidCredentials() {
    String[] headers = {"Bearer abc", "Basic", "Basic !!!", "Basic " + encode("no-colon")};
    for (String header : headers) {
      assertInvalidCredentials(requestWith(header));
    }
  }

  private void assertInvalidCredentials(MockHttpServletRequest request) {
    assertThatThrownBy(() -> interceptor.preHandle(request, response, new Object()))
        .isInstanceOfSatisfying(
            ApplicationException.class,
            e -> assertThat(e.getCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS));
  }

  private MockHttpServletRequest requestWith(String authorization) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(HttpHeaders.AUTHORIZATION, authorization);
    return request;
  }

  private String header(String login, String password) {
    return "Basic " + encode(login + ":" + password);
  }

  private String encode(String text) {
    return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
  }
}
