package org.example.finmanager.adapter.inbound.web.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.example.finmanager.application.dto.result.AuthenticatedUserDto;
import org.example.finmanager.application.exception.ApplicationException;
import org.example.finmanager.application.exception.ErrorCode;
import org.example.finmanager.application.port.inbound.UserAccessPort;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Проверяет заголовок {@code Authorization: Basic} на каждом запросе к API. Логин вошедшего
 * кладётся в атрибут запроса, откуда его берёт {@link CurrentLoginResolver}.
 */
@Component
@RequiredArgsConstructor
public class BasicAuthInterceptor implements HandlerInterceptor {

  /** Имя атрибута запроса с логином вошедшего пользователя. */
  public static final String LOGIN_ATTRIBUTE =
      BasicAuthInterceptor.class.getName() + ".LOGIN";

  private static final String BASIC_PREFIX = "Basic ";
  private static final char CREDENTIALS_SEPARATOR = ':';

  private final UserAccessPort userAccess;

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    String[] credentials = decode(header).orElseThrow(this::invalidCredentials);
    AuthenticatedUserDto user = userAccess.login(credentials[0], credentials[1]);
    request.setAttribute(LOGIN_ATTRIBUTE, user.login());
    return true;
  }

  private Optional<String[]> decode(String header) {
    boolean basic =
        header != null && header.regionMatches(true, 0, BASIC_PREFIX, 0, BASIC_PREFIX.length());
    if (!basic) {
      return Optional.empty();
    }
    String encoded = header.substring(BASIC_PREFIX.length()).trim();
    String text;
    try {
      text = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
    int separator = text.indexOf(CREDENTIALS_SEPARATOR);
    if (separator < 0) {
      return Optional.empty();
    }
    String login = text.substring(0, separator);
    String password = text.substring(separator + 1);
    return Optional.of(new String[] {login, password});
  }

  private ApplicationException invalidCredentials() {
    return new ApplicationException(ErrorCode.INVALID_CREDENTIALS);
  }
}
