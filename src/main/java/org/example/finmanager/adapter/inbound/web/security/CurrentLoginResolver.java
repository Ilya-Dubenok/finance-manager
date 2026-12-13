package org.example.finmanager.adapter.inbound.web.security;

import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Подставляет логин вошедшего пользователя в параметры с аннотацией {@link CurrentLogin}. */
@Component
public class CurrentLoginResolver implements HandlerMethodArgumentResolver {

  private static final String NOT_AUTHENTICATED_MESSAGE = "The request was not authenticated";

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return parameter.hasParameterAnnotation(CurrentLogin.class)
        && String.class.equals(parameter.getParameterType());
  }

  @Override
  public Object resolveArgument(
      MethodParameter parameter,
      ModelAndViewContainer container,
      NativeWebRequest request,
      WebDataBinderFactory binderFactory) {
    Object login =
        request.getAttribute(
            BasicAuthInterceptor.LOGIN_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
    if (login == null) {
      throw new IllegalStateException(NOT_AUTHENTICATED_MESSAGE);
    }
    return login;
  }
}
