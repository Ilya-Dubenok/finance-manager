package org.example.finmanager.adapter.inbound.web.config;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.finmanager.adapter.inbound.web.ApiPaths;
import org.example.finmanager.adapter.inbound.web.security.BasicAuthInterceptor;
import org.example.finmanager.adapter.inbound.web.security.CurrentLoginResolver;
import org.example.finmanager.adapter.inbound.web.security.MutationLockInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Подключает аутентификацию, блокировку изменений и подстановку логина в контроллеры. */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

  private static final int AUTH_ORDER = 0;
  private static final int LOCK_ORDER = 1;

  private final BasicAuthInterceptor basicAuth;
  private final MutationLockInterceptor mutationLock;
  private final CurrentLoginResolver currentLoginResolver;

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(basicAuth).addPathPatterns(ApiPaths.API_PATTERN).order(AUTH_ORDER);
    registry.addInterceptor(mutationLock).addPathPatterns(ApiPaths.API_PATTERN).order(LOCK_ORDER);
  }

  @Override
  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
    resolvers.add(currentLoginResolver);
  }
}
